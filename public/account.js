// ProMultiCam — account, subscription & payments (Firebase)
const C = window.PMC_CONFIG || {};
const V = C.sdk || '10.12.2';
const ev = () => window.dispatchEvent(new Event('pmc-auth'));
const PMC = window.PMC = {
  ready: false, user: null, profile: null, plans: {}, error: null,
  isAdmin() { return !!(this.user && C.superUid && this.user.uid === C.superUid); },
  isPro() { if (this.isAdmin()) return true; const p = this.profile; return !!(p && p.status !== 'suspended' && (p.expiry || 0) > Date.now()); },
  daysLeft() { const p = this.profile; return p ? Math.max(0, Math.ceil(((p.expiry || 0) - Date.now()) / 86400000)) : 0; }
};

try {
  const [{ initializeApp }, A, F, Fn] = await Promise.all([
    import(`https://www.gstatic.com/firebasejs/${V}/firebase-app.js`),
    import(`https://www.gstatic.com/firebasejs/${V}/firebase-auth.js`),
    import(`https://www.gstatic.com/firebasejs/${V}/firebase-firestore.js`),
    import(`https://www.gstatic.com/firebasejs/${V}/firebase-functions.js`)
  ]);
  const selfAuth = !!C.authSelf && /\.web\.app$|\.firebaseapp\.com$/.test(location.hostname);
  const app = initializeApp(selfAuth ? Object.assign({}, C.firebase, { authDomain: location.hostname }) : C.firebase);
  const auth = A.getAuth(app);
  const db = F.getFirestore(app, C.dbId || 'promulticam');
  const fns = Fn.getFunctions(app, C.region || 'asia-southeast1');
  const call = (name, data) => Fn.httpsCallable(fns, name)(data || {}).then(r => r.data);
  /* a small store on this phone for lists that rarely change (saves database reads) */
  const H = 3600000, D = 24 * H;
  const kvDb = new Promise((ok) => { try { const q = indexedDB.open('pmc_cache', 1); q.onupgradeneeded = () => q.result.createObjectStore('kv'); q.onsuccess = () => ok(q.result); q.onerror = () => ok(null); } catch (e) { ok(null); } });
  const kv = {
    get: async (k) => { const d = await kvDb; if (!d) return null; return new Promise((ok) => { try { const q = d.transaction('kv').objectStore('kv').get(k); q.onsuccess = () => ok(q.result || null); q.onerror = () => ok(null); } catch (e) { ok(null); } }); },
    set: async (k, v) => { const d = await kvDb; if (!d) return; try { d.transaction('kv', 'readwrite').objectStore('kv').put(v, k); } catch (e) {} },
    del: async (k) => { const d = await kvDb; if (!d) return; try { d.transaction('kv', 'readwrite').objectStore('kv').delete(k); } catch (e) {} }
  };
  const plain = (d) => { const o = { id: d.id, ...d.data() }; for (const k in o) if (o[k] && typeof o[k].toMillis === 'function') o[k] = o[k].toMillis(); return o; };
  let listsV = null;   // when the admin last changed templates / songs (one small read, at most every 10 minutes)
  const lists = async () => { if (listsV && Date.now() - listsV.at < 600000) return listsV;
    try { const d = (await F.getDoc(F.doc(db, 'config/lists'))).data() || {}; listsV = { at: Date.now(), tpl: d.tpl?.toMillis?.() || 0, music: d.music?.toMillis?.() || 0 }; }
    catch (e) { listsV = { at: Date.now(), tpl: -1, music: -1 }; } return listsV; };
  const cached = async (k, verKey, ttl, fetcher, force) => {
    const c = await kv.get(k); const v = verKey ? (await lists())[verKey] : 0;
    if (!force && c && Date.now() - c.at < ttl && (!verKey || v === -1 || c.v === v)) return c.data;
    try { const data = await fetcher(); kv.set(k, { at: Date.now(), v, data }); return data; } catch (e) { if (c) return c.data; throw e; } };

  Object.assign(PMC, {
    login: (email, pw) => A.signInWithEmailAndPassword(auth, email, pw),
    register: (email, pw) => A.createUserWithEmailAndPassword(auth, email, pw),
    google: async () => {
      const prov = new A.GoogleAuthProvider();
      prov.setCustomParameters({ prompt: 'select_account' });
      if (selfAuth && /Android|iPhone|iPad|Mobile/i.test(navigator.userAgent)) return A.signInWithRedirect(auth, prov);   // full-page sign-in on phones
      try { return await A.signInWithPopup(auth, prov); }
      catch (e) { if (/popup-blocked|operation-not-supported/.test(e.code || '')) return A.signInWithRedirect(auth, prov); throw e; }
    },
    reset: (email) => A.sendPasswordResetEmail(auth, email),
    logout: () => A.signOut(auth),
    createBill: (plan, promo, phone) => call('pmc_createBill', { plan, promo, phone }),
    checkPayment: (id) => call('pmc_checkPayment', { id }),
    redeem: (code) => call('pmc_redeemPromo', { code }),
    call,
    chatListen: (cb) => {
      const u = auth.currentUser; if (!u) return () => {};
      const q = F.query(F.collection(db, `supportChats/${u.uid}/messages`), F.orderBy('at', 'asc'), F.limitToLast(200));
      return F.onSnapshot(q, s => cb(s.docs.map(d => ({ id: d.id, ...d.data(), ms: d.data().at?.toMillis?.() || Date.now() }))), () => cb([]));
    },
    chatSend: async (text, topic, img) => {
      const u = auth.currentUser; if (!u) throw new Error('auth');
      text = String(text || '').trim().slice(0, 2000); if (!text && !img) return;
      const m = { from: 'user', text, at: F.serverTimestamp() }; if (img) m.img = img;
      await F.addDoc(F.collection(db, `supportChats/${u.uid}/messages`), m);
      const d = { uid: u.uid, email: u.email || '', lastMsg: (text || '📷 Gambar').slice(0, 300), lastAt: F.serverTimestamp(), lastFrom: 'user', unreadAdmin: true, unreadUser: false }; if (topic) d.topic = String(topic).slice(0, 20);
      await F.setDoc(F.doc(db, `supportChats/${u.uid}`), d, { merge: true });
    },
    chatMarkRead: async () => {
      const u = auth.currentUser; if (!u) return;
      const ref = F.doc(db, `supportChats/${u.uid}`); const s = await F.getDoc(ref);
      if (s.exists() && s.data().unreadUser) { const d = s.data(); await F.setDoc(ref, { uid: u.uid, email: d.email || u.email || '', lastMsg: d.lastMsg || '', lastAt: d.lastAt || F.serverTimestamp(), lastFrom: d.lastFrom || 'admin', unreadAdmin: !!d.unreadAdmin, unreadUser: false }); }
    },
    // public user name (same as the app): profiles/{uid}.username + usernames/{key}.uid
    unameKey: (n) => String(n).toLowerCase().replace(/\s+/g, '').replace(/\//g, '_').replace(/\./g, '_') || '_',
    uname: async (fresh) => {
      const u = auth.currentUser; if (!u) return null;
      if (!fresh && PMC._uname && PMC._unameUid === u.uid) return PMC._uname;
      try { const s = await F.getDoc(F.doc(db, `profiles/${u.uid}`)); const n = (s.exists() && s.data().username) || null; PMC._uname = n; PMC._unameUid = u.uid; return n; } catch (e) { return PMC._uname || null; }
    },
    unameFree: async (raw) => {
      const u = auth.currentUser; if (!u) return null; const n = String(raw).trim().replace(/^@/, '').trim();
      try { const s = await F.getDoc(F.doc(db, 'usernames/' + PMC.unameKey(n))); return !s.exists() || s.data().uid === u.uid; } catch (e) { return null; }
    },
    unameClaim: async (raw) => {
      const u = auth.currentUser; if (!u) return 'NETWORK'; const n = String(raw).trim().replace(/^@/, '').trim();
      if (!n || n.length > 30 || n.includes('/')) return 'BAD';
      const old = await PMC.uname(true); if (old === n) return null;
      const ref = F.doc(db, 'usernames/' + PMC.unameKey(n));
      try {
        const s = await F.getDoc(ref);
        if (s.exists() && s.data().uid !== u.uid) return 'TAKEN';
        if (!s.exists()) await F.setDoc(ref, { uid: u.uid });
        await F.setDoc(F.doc(db, `profiles/${u.uid}`), { username: n, at: F.serverTimestamp() }, { merge: true });
        if (old && PMC.unameKey(old) !== PMC.unameKey(n)) { try { await F.deleteDoc(F.doc(db, 'usernames/' + PMC.unameKey(old))); } catch (e) {} }
        PMC._uname = n; PMC._unameUid = u.uid; return null;
      } catch (e) { return /permission/i.test(e.code || '') ? 'TAKEN' : 'NETWORK'; }
    },
    // community chat: a live list that only sends what changed
    loungeListen: (cb) => {
      if (!auth.currentUser) return () => {};
      const q = F.query(F.collection(db, 'lounge'), F.orderBy('at', 'asc'), F.limitToLast(40));
      return F.onSnapshot(q, s => cb(s.docs.map(d => ({ id: d.id, ...d.data(), ms: d.data().at?.toMillis?.() || Date.now() }))), () => cb(null));
    },
    loungeSend: async (text, user) => {
      const u = auth.currentUser; if (!u) throw new Error('auth');
      text = String(text || '').trim().slice(0, 500); if (!text) return;
      await F.addDoc(F.collection(db, 'lounge'), { uid: u.uid, user, text, at: F.serverTimestamp() });
    },
    loungeDel: (id) => F.deleteDoc(F.doc(db, 'lounge/' + id)),
    // templates: shared by users, published by the super admin, and the user's own (same places as the app)
    // lists are kept on this phone to save database reads: admin templates and songs are fetched again only when the admin
    // changes them (config/lists), shared templates every 6 hours, the user's own when they save or delete one
    tplShared: (force) => cached('shared', null, 6 * H, async () => { const q = F.query(F.collection(db, 'shared'), F.orderBy('uses', 'desc'), F.limit(80)); const r = await F.getDocs(q); return r.docs.map(plain); }, force),
    tplShare: async (name, user, cat, json, cover) => { const u = auth.currentUser; if (!u) throw new Error('auth');
      await F.addDoc(F.collection(db, 'shared'), { name, user, uid: u.uid, uses: 0, cat, cover, json, at: F.serverTimestamp() }); kv.del('shared'); },
    tplUsed: (id) => F.updateDoc(F.doc(db, 'shared/' + id), { uses: F.increment(1) }).catch(() => {}),
    tplDelShared: async (id) => { await F.deleteDoc(F.doc(db, 'shared/' + id)); kv.del('shared'); },
    tplServer: (force) => cached('tpl', 'tpl', 7 * D, async () => { const r = await F.getDocs(F.query(F.collection(db, 'templates'), F.limit(200))); return r.docs.map(plain); }, force),
    tplMine: (force) => { const u = auth.currentUser; if (!u) return Promise.resolve([]);
      return cached('mine_' + u.uid, null, D, async () => { const r = await F.getDocs(F.query(F.collection(db, 'usertpl'), F.where('uid', '==', u.uid))); return r.docs.map(plain); }, force); },
    tplSaveMine: async (json) => { const u = auth.currentUser; if (!u) throw new Error('auth'); const file = 't_' + Date.now() + '.json';
      await F.setDoc(F.doc(db, 'usertpl/' + u.uid + '_' + file.replace(/\.json$/, '')), { uid: u.uid, file, json, at: F.serverTimestamp() }); kv.del('mine_' + u.uid); },
    tplDelMine: async (id) => { await F.deleteDoc(F.doc(db, 'usertpl/' + id)); const u = auth.currentUser; if (u) kv.del('mine_' + u.uid); },
    musicList: (force) => cached('music', 'music', 7 * D, async () => { const r = await F.getDocs(F.query(F.collection(db, 'music'), F.limit(300))); return r.docs.map(plain); }, force),
    // song pieces are kept too: a song is downloaded once per phone
    musicPart: async (id, k) => { const key = 'mp_' + id + '_' + k; const c = await kv.get(key); if (c && c.data) return c.data;
      const s = await F.getDoc(F.doc(db, 'musicParts/' + id + '_' + k)); const d = s.exists() ? s.data().d : null; if (d) kv.set(key, { at: Date.now(), data: d }); return d; },
    listPayments: async () => {
      if (!auth.currentUser) return [];
      const q = F.query(F.collection(db, 'payments'), F.where('uid', '==', auth.currentUser.uid));
      const s = await F.getDocs(q);
      return s.docs.map(d => ({ id: d.id, ...d.data(), created: d.data().createdAt?.toMillis?.() || 0, paid: d.data().paidAt?.toMillis?.() || 0, until: d.data().newExpiry?.toMillis?.() || 0 }))
        .sort((x, y) => y.created - x.created);
    }
  });
  A.getRedirectResult(auth).catch(() => {});

  F.onSnapshot(F.doc(db, 'config/plans'), s => { PMC.plans = s.data() || {}; ev(); }, () => {});

  let unsubUser = null;
  A.onAuthStateChanged(auth, async (u) => {
    PMC.user = u; PMC.profile = null;
    if (unsubUser) { unsubUser(); unsubUser = null; }
    if (u) {
      try { const r = await call('pmc_initUser'); PMC.profile = { expiry: r.expiry, plan: r.plan, status: r.status }; }
      catch (e) { PMC.error = e.message; }
      if (PMC._adm) { PMC._adm.forEach(f => f()); PMC._adm = null; }
      if (C.superUid && u.uid === C.superUid) {
        PMC._adm = [
          F.onSnapshot(F.query(F.collection(db, 'supportChats'), F.where('unreadAdmin', '==', true)), s => {
            PMC.adminChats = s.docs.map(d => ({ id: d.id, ...d.data(), ms: d.data().lastAt?.toMillis?.() || 0 })); ev(); window.dispatchEvent(new Event('pmc-admin'));
          }, () => {}),
          F.onSnapshot(F.query(F.collection(db, 'payments'), F.where('status', '==', 'paid')), s => {
            PMC.adminPaid = s.docs.map(d => ({ id: d.id, ...d.data(), ms: d.data().paidAt?.toMillis?.() || 0 })); ev(); window.dispatchEvent(new Event('pmc-admin'));
          }, () => {})
        ];
      }
      if (PMC._chatMeta) PMC._chatMeta();
      PMC._chatMeta = F.onSnapshot(F.doc(db, `supportChats/${u.uid}`), s => { PMC.chatUnread = !!(s.data() && s.data().unreadUser); ev(); }, () => {});
      unsubUser = F.onSnapshot(F.doc(db, `users/${u.uid}`), s => {
        const d = s.data(); if (!d) return;
        PMC.profile = { expiry: d.expiry?.toMillis?.() || 0, plan: d.plan || 'free', status: d.status || 'active', email: d.email || u.email };
        ev();
      }, () => {});
    }
    PMC.ready = true; ev();
  });
} catch (e) {
  PMC.error = 'offline'; PMC.ready = true; ev();
}

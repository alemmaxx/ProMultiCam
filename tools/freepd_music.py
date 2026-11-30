"""Add free public-domain songs from FreePD (freepd.com, no copyright, no credit needed) to the ProMultiCam music library.
Run by the 'Add FreePD music' workflow. Needs TOKEN (Google access token) and PID (Firebase project id)."""
import os, re, sys, json, base64, random, string, datetime, urllib.request, urllib.parse
TOKEN, PID = os.environ["TOKEN"], os.environ["PID"]
COUNT = int(os.environ.get("COUNT", "20"))
DB = f"https://firestore.googleapis.com/v1/projects/{PID}/databases/promulticam/documents"
PAGES = ["upbeat", "comedy", "electronic", "epic", "world", "romantic", "scoring", "misc"]
PART = 600_000

def get(url, binary=False):
    r = urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 ProMultiCam"}), timeout=60)
    d = r.read(); return d if binary else d.decode("utf-8", "replace")

def fs(method, path, body=None):
    req = urllib.request.Request(DB + "/" + path, method=method, data=json.dumps(body).encode() if body is not None else None,
                                 headers={"Authorization": "Bearer " + TOKEN, "Content-Type": "application/json"})
    return json.loads(urllib.request.urlopen(req, timeout=60).read() or b"{}")

have = set()
try:
    for d in fs("GET", "music?pageSize=300").get("documents", []):
        have.add(d["fields"].get("name", {}).get("stringValue", "").lower())
except Exception as e: print("list:", e)

# FreePD.com has closed; its CC0 music is kept on a public mirror (CC0 lets anyone copy it)
BASE = os.environ.get("SRC", "https://a.ocv.me/pub/stuff/music/freepd/")
MP3 = re.compile(r"""href=["']([^"'?#]+?\.mp3)["']""", re.I); DIR = re.compile(r"""href=["']([^"'?#]+/)["']""", re.I)
groups = {}
def crawl(url, depth):
    try: html = get(url)
    except Exception as e: print("page", url, e); return
    for h in MP3.findall(html):
        u = urllib.parse.urljoin(url, h)
        if u.startswith(BASE): groups.setdefault(url, []).append(u)
    if depth > 0:
        for h in DIR.findall(html):
            u = urllib.parse.urljoin(url, h)
            if u.startswith(BASE) and u != url and len(u) > len(url): crawl(u, depth - 1)
crawl(BASE, 2)
for g, l in groups.items(): print("folder", g[len(BASE):] or "/", len(l), "songs")
# take songs from every folder in turn, so there is a mix of moods
links = []; lists = [sorted(set(l)) for l in groups.values()]; i = 0
while any(lists) and len(links) < COUNT * 3:
    l = lists[i % len(lists)]
    if l: links.append(l.pop(len(l) // 2 if i < len(lists) else 0))
    i += 1
random.seed(1)
added = 0
for u in links:
    if added >= COUNT: break
    name = urllib.parse.unquote(u.rsplit("/", 1)[-1][:-4]).replace("_", " ").strip()
    if name.lower() in have: print("already have", name); continue
    try: data = get(urllib.parse.quote(u, safe=":/%"), True)
    except Exception as e: print("download", name, e); continue
    if len(data) > 15_000_000 or len(data) < 20_000: print("skip size", name, len(data)); continue
    sid = "".join(random.choice(string.ascii_letters + string.digits) for _ in range(20))
    n = (len(data) + PART - 1) // PART
    try:
        for k in range(n):
            fs("PATCH", f"musicParts/{sid}_{k}", {"fields": {"d": {"stringValue": base64.b64encode(data[k * PART:(k + 1) * PART]).decode()}}})
        now = datetime.datetime.utcnow().strftime("%Y-%m-%dT%H:%M:%SZ")
        fs("PATCH", f"music/{sid}", {"fields": {"name": {"stringValue": name}, "ext": {"stringValue": "mp3"}, "parts": {"integerValue": str(n)},
                                                 "size": {"integerValue": str(len(data))}, "at": {"timestampValue": now}, "src": {"stringValue": "FreePD (public domain)"}}})
        added += 1; have.add(name.lower()); print("added", name, len(data))
    except Exception as e: print("upload", name, e)
if added:
    now = datetime.datetime.utcnow().strftime("%Y-%m-%dT%H:%M:%SZ")
    fs("PATCH", "config/lists?updateMask.fieldPaths=music", {"fields": {"music": {"timestampValue": now}}})
print("ADDED", added)

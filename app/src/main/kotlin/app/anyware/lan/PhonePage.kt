package app.anyware.lan

/** Phone setup page. */
object PhonePage {
    val html = """
<!DOCTYPE html>
<html lang="en"><head>
<meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>AnyWare setup</title>
<style>
  :root { color-scheme: dark; }
  body { margin:0; font:16px/1.5 system-ui,-apple-system,Segoe UI,Roboto,sans-serif; background:#0E1133; color:#F4F6FF; }
  main { max-width:560px; margin:0 auto; padding:20px 16px 48px; }
  h1 { font-size:26px; margin:4px 0 2px; } h1 span { color:#FF3FA4; }
  h2 { font-size:18px; margin:0 0 8px; }
  .sub { color:#AEB4E8; margin:0 0 20px; }
  section { background:#181C4A; border:1px solid #2B3070; border-radius:14px; padding:16px; margin:0 0 16px; }
  ol { padding-left:20px; margin:0 0 12px; color:#D6DAF8; } li { margin:4px 0; }
  label { display:block; font-weight:600; margin:12px 0 4px; }
  input[type=text], input[type=password] { width:100%; box-sizing:border-box; padding:12px; border-radius:10px; border:1px solid #3A3F86; background:#0E1133; color:#fff; font-size:16px; }
  input[type=file] { width:100%; margin:6px 0 10px; }
  button, .btn { display:inline-block; background:linear-gradient(135deg,#FFB547,#FF3FA4,#E02BD6); color:#1A1030; font-weight:700; border:0; border-radius:10px; padding:12px 18px; font-size:16px; text-decoration:none; }
  .hint { color:#AEB4E8; font-size:14px; }
  #log div { padding:6px 0; border-top:1px solid #2B3070; font-size:14px; }
  .ok { color:#7CE3A6; } .err { color:#FF8A8A; }
  code { background:#0E1133; padding:1px 5px; border-radius:5px; }
</style></head>
<body><main>
  <h1>Any<span>Ware</span> setup</h1>
  <p class="sub">This page talks to AnyWare over your home Wi-Fi.</p>
  <p id="status" class="hint">Loading status…</p>

  <section>
    <h2>1. VPN files</h2>
    <ol>
      <li>On your VPN's website, find its <b>WireGuard configuration</b> page.</li>
      <li>Pick a <b>server in the country</b> you want and download the <code>.conf</code> file.</li>
      <li>Repeat for each country. Two servers per country is better: if a streaming service blocks one, AnyWare tries the other.</li>
    </ol>
    <input id="files" type="file" accept=".conf,text/plain" multiple>
    <button onclick="upload()">Send</button>
    <div id="log"></div>
  </section>

  <section>
    <h2>2. Keys and settings</h2>
    <label for="tmdb">TMDB API key or read access token</label>
    <input id="tmdb" type="password" placeholder="leave empty to keep the current key" autocomplete="off">
    <p class="hint" id="tmdbhint">Free at themoviedb.org ▸ Settings ▸ API. Either the API key or the API read access token works.</p>
    <label for="home">Home country (2 letters)</label>
    <input id="home" type="text" maxlength="2" placeholder="e.g. US, GB">
    <label for="audio">Preferred audio language (2 letters)</label>
    <input id="audio" type="text" maxlength="2" placeholder="en">
    <p><button onclick="save()">Save</button> <span id="saved" class="hint"></span></p>
  </section>

  <section>
    <h2>3. Test report</h2>
    <p class="hint">Everything the test screens have recorded in AnyWare, as one JSON file.</p>
    <a class="btn" id="report" href="#">Download report</a>
  </section>
</main>
<script>
const t = new URLSearchParams(location.search).get('t');
document.getElementById('report').href = '/report.json?t=' + t;
function line(text, ok) { const d = document.createElement('div'); d.className = ok ? 'ok' : 'err'; d.textContent = text; document.getElementById('log').prepend(d); }
async function status() {
  try {
    const s = await (await fetch('/status?t=' + t)).json();
    document.getElementById('status').textContent = 'AnyWare has ' + s.configs + ' config(s) for ' + (s.countries.join(', ') || 'no countries') + '. TMDB key: ' + (s.tmdbKey || (s.tmdbKeySet ? 'set' : 'not set')) + '. Home country: ' + (s.home || 'not set') + '.';
    if (s.tmdbKey === 'built in') { document.getElementById('tmdb').placeholder = 'built in, nothing needed (optional: your own key)'; document.getElementById('tmdbhint').textContent = 'AnyWare has a TMDB key built in. Only add one here to use your own instead.'; }
    if (s.home) document.getElementById('home').placeholder = s.home;
    document.getElementById('audio').placeholder = s.audio;
  } catch (e) { document.getElementById('status').textContent = 'Could not reach AnyWare. Is the Phone setup screen still open?'; }
}
async function upload() {
  const files = document.getElementById('files').files;
  if (!files.length) return line('Choose one or more .conf files first.', false);
  for (const f of files) {
    try {
      const r = await fetch('/upload?t=' + t + '&name=' + encodeURIComponent(f.name), { method: 'POST', body: await f.text() });
      const msg = await r.text();
      line(f.name + ': ' + msg, r.ok && !msg.startsWith('Error'));
    } catch (e) { line(f.name + ': ' + e, false); }
  }
  status();
}
async function save() {
  const body = new URLSearchParams({ tmdb: document.getElementById('tmdb').value, home: document.getElementById('home').value, audio: document.getElementById('audio').value });
  const r = await fetch('/settings?t=' + t, { method: 'POST', body });
  document.getElementById('saved').textContent = await r.text();
  document.getElementById('tmdb').value = '';
  status();
}
status();
</script>
</body></html>
""".trimIndent()
}

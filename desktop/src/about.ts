// About dialog content: name, version, license, links.
export function aboutHtml(): string {
  const version = "0.1.0";
  return `<h1>About PocketCast Studio</h1>
  <div class="card">
    <div class="row"><label>Version</label><span>${version}</span></div>
    <div class="row"><label>Author</label><span>Sushanka</span></div>
    <div class="row"><label>License</label><span>MIT</span></div>
    <div class="row"><label>Privacy</label><span>Nothing is collected. No data leaves your devices except the streams you send.</span></div>
    <div class="row"><label>Project</label><span>github.com/sushank001-ops/pocketcast</span></div>
    <p class="stat">Capture on your PC. Compose and multi-stream from your phone.</p>
  </div>`;
}

const assert = require('node:assert/strict');
const fs = require('node:fs');
const html = fs.readFileSync(__dirname + '/../index.html', 'utf8');
assert(Buffer.byteLength(html) < 150000);
assert(!/<(?:iframe|object|embed)\b/i.test(html));
new (require("node:vm").Script)(html.split("<script>")[1].split("</script>")[0]);
const cards = [...html.matchAll(/<a href="go:(\w+)"><img [^>]*src="data:image\/webp;base64,([^"]+)"><span>([^<]+)<\/span><\/a>/g)];
assert.equal(cards.length, 15);
assert.equal(new Set(cards.map(c => c[1])).size, 15);
const catalog = fs.readFileSync(__dirname + '/../play.html', 'utf8');
const games = JSON.parse(catalog.match(/const games=(.*?);const id=/)[1]);
for (const [, id, data, title] of cards) {
  assert.equal(games[id].name, title);
  const img = Buffer.from(data, 'base64');
  assert.equal(img.toString('ascii', 8, 12), 'WEBP');
  assert.equal(img.readUInt32LE(4) + 8, img.length);
}
console.log('15 section links and thumbnails verified');

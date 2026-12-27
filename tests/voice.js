// voice.js SPEAKER=HEX LISTENER=HEX [SECONDS]: two players of the Simple Voice Chat mod, from what the server sent them
// (voicechat:secret). The first speaks, the second listens; says what each one got.
const crypto = require('crypto'), udp = require('dgram')
const who = process.argv.slice(2, 4).map(a => {
  const [name, hex] = a.split('='), b = Buffer.from(hex, 'hex')
  return { name, key: b.subarray(0, 16), port: b.readInt32BE(16), id: b.subarray(20, 36), got: {}, heard: 0 }
})
const num = n => { const o = []; do { o.push(n & 127 | (n > 127 ? 128 : 0)); n >>>= 7 } while (n); return Buffer.from(o) }
function send(p, type, body) {
  const iv = crypto.randomBytes(12), c = crypto.createCipheriv('aes-128-gcm', p.key, iv)
  const e = Buffer.concat([iv, c.update(Buffer.concat([Buffer.from([type]), body])), c.final(), c.getAuthTag()])
  p.s.send(Buffer.concat([Buffer.from([255]), p.id, num(e.length), e]), p.port, '127.0.0.1')
}
function read(p, m) {
  let i = 1; while (m[i++] & 128);
  const e = m.subarray(i), d = crypto.createDecipheriv('aes-128-gcm', p.key, e.subarray(0, 12)); d.setAuthTag(e.subarray(-16))
  return Buffer.concat([d.update(e.subarray(12, -16)), d.final()])
}
for (const p of who) {
  p.s = udp.createSocket('udp4')
  p.s.on('message', m => {
    const b = read(p, m), type = b[0]
    if (type === 6 && !p.got.auth) p.got.auth = true
    if (type === 10) p.got.check = true
    if (type === 8) send(p, 8, Buffer.alloc(0))
    if (type === 2) { p.heard++; p.from = who.find(x => x.id.equals(b.subarray(17, 33)))?.name; p.exact = b.includes(sound) }
  })
}
const sound = Buffer.from('voice of a player, as the mod would send it'), wait = ms => new Promise(r => setTimeout(r, ms))
;(async () => {
  for (let i = 0; i < 20 && who.some(p => !p.got.check); i++) {
    for (const p of who) p.got.auth ? send(p, 9, Buffer.alloc(0)) : send(p, 5, Buffer.concat([p.id, p.key]))
    await wait(500)
  }
  for (const p of who) console.log('VOICE', p.name, p.got.check ? 'connected' : p.got.auth ? 'known' : 'no answer')
  for (let i = 0; i < 50; i++) {
    const n = Buffer.alloc(9); n.writeBigInt64BE(BigInt(i)); send(who[0], 1, Buffer.concat([num(sound.length), sound, n])); await wait(20)
  }
  await wait(1000)
  for (const p of who) console.log('VOICE', p.name, 'hears', p.heard > 25 ? `${p.from}, ${p.exact ? 'the same sound' : 'another sound'}` : p.heard ? 'a few pieces' : 'nothing')
  process.exit()
})()

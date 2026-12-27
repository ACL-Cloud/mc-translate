// bot.js PORT NAME: a Bedrock Edition player without an account, to see what Geyser gives such players.
// Its RakNet part has a build for "linux-5-x64" only: link node_modules/raknet-native/prebuilds/linux-$(uname -r | cut -d. -f1)-x64 to it.
// Commands on standard input: say TEXT, pos, chunks, inv, quit. Needs: npm i bedrock-protocol@3.62.0 (NODE_PATH).
const bedrock = require('bedrock-protocol')
const [port, name] = process.argv.slice(2)
const say = (...a) => console.log(a.join(' ').replace(/\n/g, '\\n'))
let me, at = null, chunks = 0, slots = {}, shown = false
const c = bedrock.createClient({ host: '127.0.0.1', port: +port, username: name, offline: true, skipPing: true, useRaknetWorkers: false, connectTimeout: 40000 })
const text = t => { try { return flat(JSON.parse(t)) } catch { return t } }
const flat = t => typeof t === 'string' ? t : Array.isArray(t) ? t.map(flat).join('') : (t.text || '') + (t.translate || '') + (t.rawtext || t.extra || []).map(flat).join('')
c.on('error', e => say('DISCONNECT error', e.message))
c.on('kick', r => say('DISCONNECT', r.message || r.reason))
c.on('close', () => { say('DISCONNECT closed'); process.exit() })
c.on('start_game', p => { at = p.player_position; me = p.runtime_entity_id; say('JOIN', p.player_gamemode, 'level', p.world_name || '') })
c.on('spawn', () => { if (!shown) say('SPAWN'); shown = true })
c.on('level_chunk', () => chunks++)
c.on('text', p => say(p.type === 'tip' || p.type === 'jukebox_popup' ? 'BAR' : 'CHAT', p.source_name ? `<${p.source_name}>` : '', text(p.message), (p.parameters || []).join(' ')))
c.on('move_player', p => { if (p.runtime_id == me) at = p.position })
c.on('set_title', p => say('TITLE', p.type, p.text))
c.on('modal_form_request', p => say('FORM', p.data))
c.on('inventory_slot', p => { if (p.window_id === 'inventory' || p.window_id === 0) slots[p.slot] = p.item })
c.on('inventory_content', p => { if (p.window_id === 'inventory' || p.window_id === 0) p.input.forEach((x, i) => { slots[i] = x }) })
require('readline').createInterface({ input: process.stdin }).on('line', l => {
  const [w, ...r] = l.trim().split(' '), t = r.join(' ')
  if (w === 'say' && t.startsWith('/')) c.queue('command_request', { command: t, origin: { type: 'player', uuid: c.profile.uuid || '00000000-0000-0000-0000-000000000000', request_id: '', player_entity_id: 0n }, internal: false, version: 'latest' })
  else if (w === 'say') c.queue('text', { needs_translation: false, category: 'authored', type: 'chat', source_name: name, message: t, xuid: '', platform_chat_id: '', has_filtered_message: false, chat: 'chat', whisper: 'whisper', announcement: 'announcement', filtered_message: '' })
  if (w === 'pos') say('POS', at && [at.x, at.y, at.z].map(v => v.toFixed(1)).join(' '))
  if (w === 'chunks') say('CHUNKS', chunks > 40 ? 'enough' : chunks)
  if (w === 'inv') say('INV', Object.entries(slots).filter(([, i]) => i && i.network_id).map(([n, i]) => `${n}:${i.count}`).join(' '))
  if (w === 'quit') { c.close(); process.exit() }
})

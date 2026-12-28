#!/usr/bin/env python3
"""discord.py PORT CERT KEY LOG: a Discord of our own for the plugins that speak to it, reached as a web proxy.
Knows one guild with one text channel, a bot, and Carol, who owns the guild. What the plugin sends is written to LOG;
lines on the standard input make Carol speak: `say TEXT` in the channel, `dm TEXT` to the bot alone."""
import base64, hashlib, json, re, socket, ssl, struct, sys, threading, time, zlib
port, cert, key, out = int(sys.argv[1]), sys.argv[2], sys.argv[3], open(sys.argv[4], 'w', buffering=1)
tls = ssl.SSLContext(ssl.PROTOCOL_TLS_SERVER); tls.load_cert_chain(cert, key)
GUILD, CHANNEL, BOT, CAROL, OWNER, PRIVATE = '100000000000000001', '100000000000000002', '100000000000000003', '100000000000000004', '100000000000000005', '100000000000000006'
NOW = '2026-12-01T00:00:00.000000+00:00'
def user(i, name, bot=False): return {'id': i, 'username': name, 'discriminator': '0001', 'avatar': None, 'bot': bot, 'public_flags': 0, 'flags': 0}
bot, carol = user(BOT, 'testbot', True), user(CAROL, 'carol')
def member(u, roles=()): return {'user': u, 'nick': None, 'roles': list(roles), 'joined_at': NOW, 'premium_since': None, 'deaf': False, 'mute': False, 'pending': False}
members = [member(bot, [OWNER]), member(carol, [OWNER])]
def role(i, name, position, permissions): return {'id': i, 'name': name, 'color': 0, 'hoist': False, 'position': position, 'permissions': permissions, 'managed': False, 'mentionable': False}
channel = {'id': CHANNEL, 'type': 0, 'name': 'general', 'position': 0, 'permission_overwrites': [], 'topic': None, 'nsfw': False, 'last_message_id': None, 'rate_limit_per_user': 0, 'parent_id': None, 'guild_id': GUILD}
private = {'id': PRIVATE, 'type': 1, 'last_message_id': None, 'recipients': [carol]}
guild = {'id': GUILD, 'name': 'Test guild', 'icon': None, 'splash': None, 'owner_id': CAROL, 'region': 'europe', 'afk_channel_id': None, 'afk_timeout': 300, 'verification_level': 0, 'default_message_notifications': 0,
    'explicit_content_filter': 0, 'mfa_level': 0, 'nsfw_level': 0, 'premium_tier': 0, 'premium_subscription_count': 0, 'preferred_locale': 'en-US', 'system_channel_id': None, 'system_channel_flags': 0, 'rules_channel_id': None,
    'public_updates_channel_id': None, 'vanity_url_code': None, 'description': None, 'banner': None, 'max_members': 250000, 'max_presences': None, 'features': [], 'emojis': [], 'stickers': [], 'threads': [], 'stage_instances': [],
    'roles': [role(GUILD, '@everyone', 0, '1071698660929'), role(OWNER, 'Owner', 1, '8')], 'channels': [channel], 'members': members, 'member_count': 2, 'large': False, 'joined_at': NOW, 'unavailable': False, 'voice_states': [], 'presences': []}
ids = 200000000000000000; lock = threading.Lock(); sessions = []
def fresh():
    global ids
    with lock: ids += 1; return str(ids)
def message(where, author, d):
    m = {'id': fresh(), 'channel_id': where, 'author': author, 'content': d.get('content') or '', 'timestamp': NOW, 'edited_timestamp': None, 'tts': False, 'mention_everyone': False, 'mentions': [], 'mention_roles': [], 'attachments': [],
         'embeds': [{'type': 'rich'} | e for e in d.get('embeds') or ([d['embed']] if d.get('embed') else [])], 'pinned': False, 'type': 0, 'components': [], 'reactions': [], 'nonce': d.get('nonce')}
    if where == CHANNEL: m.update(guild_id=GUILD, member={k: v for k, v in member(author, [OWNER]).items() if k != 'user'})
    return m
def tell(kind, data):
    for s in list(sessions): s.event(kind, data)
class Session:
    """One connection of the bot to the gateway."""
    def __init__(s, c, f, packed): s.c, s.f, s.n, s.lock, s.z = c, f, 0, threading.Lock(), zlib.compressobj() if packed else None
    def frame(s, op, b): s.c.sendall(bytes([0x80 | op]) + (bytes([len(b)]) if len(b) < 126 else b'\x7e' + struct.pack('>H', len(b)) if len(b) < 65536 else b'\x7f' + struct.pack('>Q', len(b))) + b)
    def send(s, d):
        b = json.dumps(d).encode()
        with s.lock:
            if s.z: s.frame(2, s.z.compress(b) + s.z.flush(zlib.Z_SYNC_FLUSH))
            else: s.frame(1, b)
    def event(s, kind, data): s.n += 1; s.send({'op': 0, 's': s.n, 't': kind, 'd': data})
    def run(s):
        s.send({'op': 10, 's': None, 't': None, 'd': {'heartbeat_interval': 41250, '_trace': []}}); text = b''
        while True:
            h = s.f.read(2)
            if len(h) < 2: return
            n = h[1] & 127
            if n == 126: n = struct.unpack('>H', s.f.read(2))[0]
            elif n == 127: n = struct.unpack('>Q', s.f.read(8))[0]
            mask = s.f.read(4) if h[1] & 128 else bytes(4); b = bytes(x ^ mask[i & 3] for i, x in enumerate(s.f.read(n))); op = h[0] & 15
            if op == 8:
                with s.lock: s.frame(8, b[:2])
                return
            if op == 9:
                with s.lock: s.frame(10, b)
                continue
            if op not in (0, 1, 2): continue
            text += b
            if not h[0] & 128: continue
            d = json.loads(text); text = b''
            if d['op'] == 1: s.send({'op': 11, 's': None, 't': None, 'd': None})
            elif d['op'] == 2:
                s.event('READY', {'v': 8, 'user': bot | {'verified': True, 'mfa_enabled': False, 'email': None}, 'guilds': [{'id': GUILD, 'unavailable': True}], 'session_id': 'one', 'relationships': [], 'private_channels': [], 'presences': [],
                                  'application': {'id': BOT, 'flags': 0}, 'shard': [0, 1], '_trace': []})
                s.event('GUILD_CREATE', guild); sessions.append(s); out.write('CONNECTED\n')
            elif d['op'] == 3: out.write('STATUS ' + ' '.join(a.get('name', '') for a in d['d'].get('activities') or []) + '\n')
            elif d['op'] == 8:
                r = d['d']; g = r['guild_id']; g = g[0] if isinstance(g, list) else g
                s.event('GUILD_MEMBERS_CHUNK', {'guild_id': g, 'members': members, 'chunk_index': 0, 'chunk_count': 1, 'not_found': [], **({'nonce': r['nonce']} if r.get('nonce') else {})})
def shown(d):
    """The words of a message, as someone reads them."""
    t = [d.get('content') or '']
    for e in d.get('embeds') or ([d['embed']] if d.get('embed') else []):
        t += ['[' + ' | '.join(str(x) for x in ((e.get('author') or {}).get('name'), e.get('title'), e.get('description'), *(f"{f['name']}={f['value']}" for f in e.get('fields') or []), f"colour {e.get('color')}") if x) + ']']
    return ' '.join(x for x in t if x)
def plain(path): return re.sub(r'\d{17,}', 'ID', path)
def rest(verb, path, d):
    if verb == 'GET' and path.endswith('/gateway/bot'): return {'url': 'wss://gateway.discord.gg', 'shards': 1, 'session_start_limit': {'total': 1000, 'remaining': 999, 'reset_after': 14400000, 'max_concurrency': 1}}
    if verb == 'GET' and path.endswith('/gateway'): return {'url': 'wss://gateway.discord.gg'}
    if path.endswith('/users/@me/channels'): return private
    if path.endswith('/users/@me'): return bot | {'verified': True, 'mfa_enabled': False, 'email': None}
    if path.endswith('/applications/@me'): return {'id': BOT, 'name': 'testbot', 'icon': None, 'description': '', 'summary': '', 'bot_public': False, 'bot_require_code_grant': False, 'verify_key': '', 'team': None, 'owner': carol, 'flags': 0}
    m = re.search(r'/channels/(\d+)/messages$', path)
    if verb == 'POST' and m:
        out.write(('DM ' if m[1] == PRIVATE else 'MESSAGE ') + shown(d).replace('\n', '\\n') + '\n'); r = message(m[1], bot, d); threading.Timer(.05, tell, ('MESSAGE_CREATE', r)).start(); return r
    if verb == 'PATCH' and path.endswith(CHANNEL): out.write('TOPIC ' + str(d.get('topic')) + '\n'); channel.update({k: v for k, v in d.items() if k in channel}); tell('CHANNEL_UPDATE', channel); return channel
    if '/commands' in path: return [x | {'id': fresh(), 'application_id': BOT, 'version': fresh()} for x in d] if isinstance(d, list) else []
    if verb == 'GET' and path.endswith('/webhooks'): return []
    if verb == 'DELETE' or '/reactions/' in path or path.endswith('/typing'): out.write(f"{verb} {plain(path)}\n"); return None
    out.write(f"{verb} {plain(path)}\n"); return {}
def serve(c):
    try:
        f = c.makefile('rb'); first = f.readline().decode().split()
        while f.readline().strip(): pass
        if len(first) < 2 or first[0] != 'CONNECT' or not re.search(r'(^|\.)discord(app)?\.(com|gg)(:|$)', first[1]): c.sendall(b'HTTP/1.1 502 Not here\r\nContent-Length: 0\r\nConnection: close\r\n\r\n'); return
        c.sendall(b'HTTP/1.1 200 OK\r\n\r\n'); f.detach(); c = tls.wrap_socket(c, server_side=True); f = c.makefile('rb')
        while True:
            first = f.readline().decode().split()
            if len(first) < 2: return
            h = {}
            while (l := f.readline().decode().strip()): k, _, v = l.partition(':'); h[k.lower()] = v.strip()
            if h.get('upgrade', '').lower() == 'websocket':
                a = base64.b64encode(hashlib.sha1((h['sec-websocket-key'] + '258EAFA5-E914-47DA-95CA-C5AB0DC85B11').encode()).digest()).decode()
                c.sendall(f'HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: {a}\r\n\r\n'.encode())
                s = Session(c, f, 'zlib-stream' in first[1])
                try: s.run()
                finally:
                    if s in sessions: sessions.remove(s)
                return
            if 'chunked' in h.get('transfer-encoding', ''):
                b = b''
                while (n := int(f.readline(), 16)): b += f.read(n); f.readline()
                f.readline()
            else: b = f.read(int(h.get('content-length', 0)))
            path = first[1].partition('?')[0]
            if 'multipart' in h.get('content-type', ''):
                m = re.search(rb'name="payload_json".*?\r\n\r\n(.*?)\r\n--', b, re.S); d = json.loads(m[1]) if m else {}
            else: d = json.loads(b) if b.strip() else {}
            r = rest(first[0], path, d); b = b'' if r is None else json.dumps(r).encode()
            c.sendall(f'HTTP/1.1 {"204 No Content" if r is None else "200 OK"}\r\nContent-Type: application/json\r\nContent-Length: {len(b)}\r\nDate: {time.strftime("%a, %d %b %Y %H:%M:%S GMT", time.gmtime())}\r\n\r\n'.encode() + b)
    except (OSError, ValueError) as e: print('discord:', repr(e), file=sys.stderr)
    finally: c.close()
def speak():
    for l in sys.stdin:
        how, _, words = l.rstrip('\n').partition(' '); m = message(PRIVATE if how == 'dm' else CHANNEL, carol, {'content': words})
        if how == 'dm': tell('CHANNEL_CREATE', private)
        tell('MESSAGE_CREATE', m)
threading.Thread(target=speak, daemon=True).start()
l = socket.create_server(('127.0.0.1', port), reuse_port=False)
while True: threading.Thread(target=serve, args=(l.accept()[0],), daemon=True).start()

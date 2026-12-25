import json, subprocess, urllib.request

p = subprocess.run(['git', 'credential', 'fill'], input='protocol=https\nhost=github.com\n\n', capture_output=True, text=True)
token = None
for line in p.stdout.splitlines():
    if line.startswith('password='):
        token = line.split('=', 1)[1]
hdr = {'Authorization': 'Bearer ' + token}

try:
    old = json.load(urllib.request.urlopen('https://api.github.com/repos/skibiditees/ims/releases/tags/v1.0.0'))
    req = urllib.request.Request('https://api.github.com/repos/skibiditees/ims/releases/%d' % old['id'], method='DELETE', headers=hdr)
    urllib.request.urlopen(req)
    print('deleted old release')
except Exception as e:
    print('old release:', e)

body = json.dumps({
    'tag_name': 'v1.1',
    'name': 'Ims 1.1',
    'body': 'Version 1.1: chats now ignore the server port, so different ports of the same server share one chat history. Old chat folders with a port are reused automatically.'
}).encode()
req = urllib.request.Request('https://api.github.com/repos/skibiditees/ims/releases', data=body, method='POST', headers={**hdr, 'Content-Type': 'application/json'})
rel = json.load(urllib.request.urlopen(req))
print('release', rel['id'], rel['html_url'])
up = rel['upload_url'].split('{')[0]
for name in ['ims-1.21.11-1.1.jar', 'ims-26.3-1.1.jar']:
    data = open('dist/' + name, 'rb').read()
    req = urllib.request.Request(up + '?name=' + name, data=data, method='POST', headers={**hdr, 'Content-Type': 'application/java-archive'})
    a = json.load(urllib.request.urlopen(req))
    print('asset', a['name'], a['size'])

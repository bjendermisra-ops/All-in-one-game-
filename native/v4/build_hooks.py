from pathlib import Path
import hashlib,json,re
base=Path(__file__).resolve().parent.parent
raw=base/'playdeck-v4/raw'
cat={g['id']:g for g in json.loads((raw/'playdeck_catalog.json').read_text())['games']}
# Gate only the selected layout action; no interception of input or unrelated events.
gate=r'''(function(s){
if(s.__pdWrap)return;
var p=null, seq=0, worker=typeof window==="undefined", oldAck=s.__pdAck,oldDone=s.__pdDone;
function ack(t){if(p&&p.t===t){clearTimeout(p.timer);p.timer=setTimeout(function(){done(t)},90000)}else if(oldAck)oldAck(t)}
function done(t){if(!p||p.t!==t){if(oldDone)oldDone(t);return}var x=p;p=null;clearTimeout(x.timer);x.fn.apply(x.ctx,x.args)}
s.__pdAck=ack;s.__pdDone=done;
if(worker)s.addEventListener("message",function(e){var d=e.data||{};if(d.__pdAck)ack(d.__pdAck);if(d.__pdDone)done(d.__pdDone)});
s.__pdWrap=function(fn){return function(){if(p)return;if(!worker&&(!s.DeckGame||!s.DeckGame.roundBreak))return fn.apply(this,arguments);
var t="r"+Date.now()+"_"+(++seq)+"_"+Math.random().toString(36).slice(2,8);
p={t:t,fn:fn,ctx:this,args:Array.prototype.slice.call(arguments),timer:setTimeout(function(){done(t)},1300)};
try{if(worker)s.postMessage({__pdRound:t});else s.DeckGame.roundBreak(t)}catch(e){done(t)}
}};
})(self);
'''
bridge=r'''(function(w){
if(!w.Worker||w.__pdWorkerBridge)return;w.__pdWorkerBridge=true;var Old=w.Worker, routes=new Map();
w.Worker=new Proxy(Old,{construct:function(T,args){var worker=Reflect.construct(T,args);worker.addEventListener("message",function(e){var d=e.data||{};if(!d.__pdRound)return;var t=d.__pdRound;routes.set(t,worker);if(w.DeckGame&&w.DeckGame.roundBreak){try{w.DeckGame.roundBreak(t)}catch(e){w.__pdDone(t)}}else w.__pdDone(t)});return worker}});
w.__pdAck=function(t){var k=routes.get(t);if(k)k.postMessage({__pdAck:t})};
w.__pdDone=function(t){var k=routes.get(t);if(k){routes.delete(t);k.postMessage({__pdDone:t})}};
})(window);
'''
spec={
'rabbit':('rabbit-game',3,{847941993818772:51,462892604467267:53,737540220997253:53}),
'math':('seven-games/Math-game-',3,{378231943220851:42}),
'ride':('seven-games/City-ride',3,{171075909810876:64}),
'arch':('seven-games/archerheron',3,{963203738412257:97,228017971126321:98}),
'dog':('release15/8-Rescue-Dog-Puzzle',3,{237209847929625:87,379613591615489:60,334524092171919:87}),
'frog':('release15/6-Hungry-Frog',3,{450550735784920:82}),
'connect':('release15/10-Connect-Image-Puzzle',3,{345517192205121:61,443221152316275:69}),
'bounce':('release15/Con-Hero-Bounce',3,{211508917232808:100}),
'dig':('release15/12-Diamonds-Digger',3,{670467412584163:96}),
'city':('seven-games/City-hero-',2,{8292154818627402:54}),
'wreck':('seven-games/wrecked',2,{259387084402444:108}),
'viking':('seven-games/viking-way',2,{530218274759805:47}),
'rob':('seven-games/Rob-runner-',2,{873860354846952:59}),
}
catalog={}
def emit(id,path,original,patched,kind,ext):
 sha=hashlib.sha256(original.read_bytes()).hexdigest()
 assert sha==cat[id]['files'][path]['sha'],(id,path,sha,cat[id]['files'][path]['sha'])
 res='pd_'+id+'_'+kind
 (raw/(res+'.'+ext)).write_text(patched)
 catalog.setdefault(id,{})[path]={'sha':sha,'res':res}
def table(s,st):
 depth=0;quote=None;esc=False;parts=[];begin=st+1
 for i in range(st,len(s)):
  c=s[i]
  if quote:
   if esc:esc=False
   elif c=='\\':esc=True
   elif c==quote:quote=None
  elif c in ('"',"'","`"):quote=c
  elif c=='[':depth+=1
  elif c==']':
   depth-=1
   if depth==0:
    if s[begin:i].strip():parts.append(s[begin:i].strip())
    return i,parts
  elif c==',' and depth==1:
   parts.append(s[begin:i].strip());begin=i+1
 raise ValueError('table')
for id,(folder,ver,events) in spec.items():
 root=base/folder;rp='scripts/c3runtime.js' if ver==3 else 'c2runtime.js';dp='data.json' if ver==3 else 'data.js'
 rt=(root/rp).read_text();data=json.loads((root/dp).read_text())
 st=rt.find('[',rt.find('return',rt.rfind('C3_GetObjectRefTable'))) if ver==3 else list(re.finditer(r'return\s*\[',rt))[-1].end()-1
 end,refs=table(rt,st)
 mapping={r:len(refs)+i for i,r in enumerate(sorted(set(events.values())))}
 found=set()
 def scan(x):
  if not isinstance(x,list):return
  if len(x)>=(8 if ver==3 else 7) and x[0]==0 and isinstance(x[4],int) and x[4] in events:
   r=events[x[4]];actions=x[7 if ver==3 else 6]
   for a in actions:
    if isinstance(a,list) and len(a)>1 and a[1]==r:a[1]=mapping[r];found.add(x[4])
  for y in x:scan(y)
 scan(data['project']);assert found==set(events),(id,found,events)
 extra=','.join('self.__pdWrap('+refs[r]+')' for r in sorted(mapping))
 print(id,len(refs),[(r,refs[r]) for r in mapping],len(found))
 tail=rt[:end].rstrip();sep='' if tail.endswith(',') else ','
 emit(id,rp,root/rp,gate+tail+sep+'\n'+extra+'\n'+rt[end:],'runtime','js')
 emit(id,dp,root/dp,json.dumps(data,separators=(',',':'),ensure_ascii=False),'data','json' if ver==3 else 'js')
 if ver==3:
  mp='scripts/main.js';original=(root/mp).read_text()
  emit(id,mp,root/mp,bridge+original,'main','js')
(raw/'pd_hooks.json').write_text(json.dumps(catalog,separators=(',',':')))

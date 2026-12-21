from pathlib import Path
import sys
root=Path(__file__).resolve().parent.parent
html=(root/'index.html').read_text()
output=Path(sys.argv[1]) if len(sys.argv)>1 else Path('playdeck_hub.html')
# App shell reuses published hub artwork and preferences with local-only launch.
start=html.index('function launch(g,b){')
end=html.index('// Keep the game viewport',start)
html=html[:start]+'''function launch(g,b){
 if(!g)return;recent=[g.id,...recent.filter(i=>i!==g.id)];save('recent',recent);
 if(tab==='Recent')render();NativeDeck.play(g.id);
}
'''+html[end:]
# add controls outside game, downloads visible only locally
extra='''<style>.native-tools{display:flex;gap:8px;flex-wrap:wrap;margin:8px 12px 12px}.native-tools button,.native-tools select,.native-dl{color:#cefa5e;background:#191a25;border:1px solid #353946;border-radius:12px;padding:10px;font:inherit}.native-tools select{max-width:150px}.native-tools span{color:#a7a9ba;font-size:12px;align-self:center}.native-dl{display:block;width:100%;margin-top:6px;font-size:12px}.card .native-dl{position:relative;z-index:2}.native-tools button:disabled{opacity:.5}</style>'''
html=html.replace('</head>',extra+'</head>',1)
native='''<script>
const nativeBar=document.createElement('div');nativeBar.className='native-tools';nativeBar.innerHTML='<button id="deckDownloads">Downloads</button><button id="deckSettings">Settings</button><button id="deckWallet">Coins</button><button id="deckShare">Share</button><span id="deckStatus" role="status"></span>';document.getElementById('grid').before(nativeBar);
const priorRender=render;render=function(){priorRender();updateOffline()};
function updateOffline(){let status={};try{status=JSON.parse(NativeDeck.status())}catch{};document.querySelectorAll('#grid article').forEach(card=>{let a=card.querySelector('[data-play]');if(!a)return;let id=a.dataset.play, b=card.querySelector('.native-dl');if(!b){b=document.createElement('button');b.className='native-dl';card.append(b);b.onclick=e=>{e.stopPropagation();NativeDeck.download(id)}}let s=status[id]||{};b.textContent=s.ready?'✓ Offline ready':s.busy?'Saving '+(s.percent||0)+'%':'Save offline · '+(s.mb||0)+' MB';b.disabled=!!s.ready||!!s.busy;let share=card.querySelector('.native-share');if(!share){share=document.createElement('button');share.className='native-dl native-share';share.textContent='Share game';card.append(share);share.onclick=e=>{e.stopPropagation();NativeDeck.share(id)}}});}
window.deckRefresh=function(){updateOffline();document.getElementById('deckWallet').textContent='Coins · '+NativeDeck.coins()};
document.getElementById('deckDownloads').onclick=()=>NativeDeck.storage();document.getElementById('deckSettings').onclick=()=>NativeDeck.settings();document.getElementById('deckWallet').onclick=()=>NativeDeck.wallet();document.getElementById('deckShare').onclick=()=>NativeDeck.share('');deckRefresh();
</script>'''
html=html.replace('</body>',native+'</body>',1)
output.write_text(html)

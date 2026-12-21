'use strict';
const assert=require('node:assert/strict'),fs=require('node:fs'),vm=require('node:vm');
const html=fs.readFileSync(__dirname+'/../index.html','utf8');
assert(!html.includes('id="menu"'));
const entries={},listeners={},storage=new Map();
const element=()=>({style:{},value:'',classList:{add(){},remove(){}},focus(){},isConnected:true,addEventListener(event,handler){this[event]=handler},replaceChildren(child){this.frame=child}});
for(const m of html.matchAll(/ id="([\w-]+)"/g))entries[m[1]]=element();
const document={getElementById:id=>entries[id],body:element(),createElement:element,querySelectorAll:()=>[]};
const window={scrollY:100,scrollTo(){},addEventListener:(e,f)=>listeners[e]=f};
const history={pushState(s){this.state=s},back(){listeners.popstate()}};
const c={window,document,history,location:{href:'https://localhost/'},URL,localStorage:{getItem:k=>storage.get(k),setItem:(k,v)=>storage.set(k,v)},setTimeout(){},clearTimeout(){},matchMedia:()=>({matches:false})};
vm.runInNewContext(html.split('<script>')[1].split('</script>')[0]+';this.catalog=games;',c);
assert.equal(c.catalog.length,15);assert.equal(new Set(c.catalog.map(g=>g.url)).size,15);assert.equal(entries.count.textContent,15);
let tests=0;
for(const game of c.catalog){
 assert.equal(new URL(game.url).protocol,'https:');
 assert(entries.grid.innerHTML.includes(game.url));
 for(const [width,height] of [[320,568],[360,800],[412,915],[686,1404],[844,390],[1404,686],[800,1280],[1280,800]]){
  Object.assign(entries.stage,{clientWidth:width,clientHeight:height});
  c.launch(game,entries.home);
  const f=entries.stage.frame;assert.equal(f.src,game.url);f.onload();assert(entries.splash.hidden);
  const [sx,sy]=f.style.transform.split('scale(')[1].slice(0,-1).split(',').map(Number);
  const angle=f.style.transform.includes('rotate(90deg)');
  const w=parseFloat(f.style.width)*sx,h=parseFloat(f.style.height)*sy;
  assert(Math.abs((angle?h:w)-width)<0.01&&Math.abs((angle?w:h)-height)<0.01);
  assert.equal(angle,!!game.portrait&&width>height);
  if(tests%2)window.PlayDeck.back();else listeners.popstate();
  assert(entries.player.hidden);assert(!entries.stage.frame);assert(!entries.hub.inert);tests++;
 }
}
entries.search.value='bhaktigems';entries.search.oninput();assert.equal(entries.count.textContent,1);
c.go('Recent');assert.equal(entries.count.textContent,15);
c.go('Discover');entries.hub.click({target:{closest:()=>({dataset:{heart:'rabbit'}})}});c.go('Favorites');assert.equal(entries.count.textContent,1);
c.go('Discover');entries.hub.click({target:{closest:()=>({dataset:{filter:'Puzzle'}})}});assert.equal(entries.count.textContent,3);
entries.shuffle.onclick();assert(c.catalog.some(g=>g.genre==='Puzzle'&&g.url===entries.stage.frame.src));window.PlayDeck.back();
console.log('PASS:',tests,'simulated viewport/return cases, 15 links, search, favorites, recent, puzzle filter, surprise selection');

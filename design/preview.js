// Illustrative state wiring only: no gravity loop, randomizer, lock delay or storage.
const $ = id => document.getElementById(id);
const shapes = { T:[[1,0],[0,1],[1,1],[2,1]], O:[[0,0],[1,0],[0,1],[1,1]], I:[[0,0],[1,0],[2,0],[3,0]], L:[[2,0],[0,1],[1,1],[2,1]] };
const colors = { T:'#c98dec', O:'#f8cd6f', I:'#69dceb', L:'#f5a66c', J:'#779cf3', S:'#85d1a4', Z:'#f98a90' };
const sample = [
  'J.........', 'JJ.SS.....', 'J.SS....LO', 'ZZS.T..LLO', 'IZZ.TT.LOO', 'IOOOT.JJOO', 'IOOSSZJJ.L', 'IIIISZZL.J'
];
let state, pile, active, next, score, lines, best=2400, record, flash=[];
const points = a => a.cells.map(([x,y])=>[x+a.x,y+a.y]);
const piece = (type,x,y)=>({type,x,y,cells:shapes[type]});
const spawn = type => piece(type,type==='O'?4:3,0);
const level = () => Math.floor(lines/10)+1;
const digit = v => v.toLocaleString('zh-CN');
const valid = a => points(a).every(([x,y])=>x>=0&&x<10&&y>=0&&y<20&&!pile.some(p=>p.x===x&&p.y===y));
function fromBottom(rows){return rows.flatMap((row,i)=>[...row].flatMap((type,x)=>type==='.'?[]:[{type,x,y:20-rows.length+i}]));}
function begin(fixture='fresh'){
  score=0; lines=0; flash=[]; record=false; pile=[]; active=spawn('T'); next='O';
  if(fixture==='sample') {pile=fromBottom(sample);active=piece('T',4,6);score=1400;lines=12;}
  if(fixture==='clear') {pile=fromBottom(['OO......LL','JJ....SSLL']);active=piece('I',2,19);score=900;lines=9;}
  if(fixture==='topout') {
    pile=fromBottom([
      '....T.....','...TTT....','....JJJ...','....J.J...','...IJ.....',
      '...I.SS...','...ISS....','...IL.....','..LLL.OO..','...ZZ.OO..',
      '..ZZTT....','...TTJJ...','..LL..JL..','..LL..JL..','..ZZZLLL..',
      '..TSZZ.LLO','..TSSSL.LO','..TTJS.OOO','JJILJJS.OL',
    ]); active=piece('O',0,17); next='T'; score=4200; lines=24;
    best=score; record=true;
  }
  show('playing');
}
function cell(el,x,y,type,kind='',mini=false){
  const node=document.createElement('span'); node.className=`cell ${kind}`; node.style.setProperty('--cell',colors[type]);
  node.style.left=`${mini?x:1.5+x*27}px`; node.style.top=`${mini?y:1.5+y*27}px`; el.append(node);
}
function render(){
  const board=$('board-grid'); board.replaceChildren();
  for(const p of pile)cell(board,p.x,p.y,p.type);
  if(active && ['playing','paused','confirm'].includes(state)){
    let landing=active;
    while(valid({...landing,y:landing.y+1})) landing={...landing,y:landing.y+1};
    const current=points(active);
    for(const [x,y] of points(landing))if(!current.some(([i,j])=>i===x&&j===y))cell(board,x,y,active.type,'ghost');
    current.forEach(([x,y])=>cell(board,x,y,active.type,'active'));
  }
  for(const y of flash){const stripe=document.createElement('span');stripe.className='clear-stripe';stripe.style.top=`${y*27+13}px`;board.append(stripe);}
  for(const [id,value] of Object.entries({score,best,lines,level:level()})) $(id).setAttribute('text',digit(value));
  const socket=$('next-shape');socket.replaceChildren();
  const visible=next && state!=='ready' && state!=='ended';
  socket.setAttribute('aria-label',visible?`${next} 形方块`:state==='ended'?'本局已结束':'尚未开始');
  if(visible) {
    const cells=shapes[next], w=1+Math.max(...cells.map(p=>p[0])),h=1+Math.max(...cells.map(p=>p[1]));
    cells.forEach(([x,y])=>cell(socket,(124-w*17)/2+x*17,(56-h*17)/2+y*17,next,'',true));
  }
}
function show(nextState){
  state=nextState; document.body.dataset.state=state;
  for(const name of ['ready','playing','paused','confirm','ended']) $(`${name}-view`).hidden=name!==state;
  render();
}
function menu(){score=0;lines=0;active=null;next=null;pile=[];flash=[];show('ready');}
function lock(){
  pile.push(...points(active).map(([x,y])=>({x,y,type:active.type})));
  const rows=Array.from({length:20},(_,i)=>i).filter(y=>pile.filter(p=>p.y===y).length===10);
  if(rows.length){
    score+=[0,100,300,500,800][rows.length]*level(); lines+=rows.length;
    if(score>best){best=score;record=true;}
    pile=pile.filter(p=>!rows.includes(p.y)).map(p=>({...p,y:p.y+rows.filter(y=>y>p.y).length}));
    // Hold an outline at the bottom in this fixture only, so the transient cue can be inspected.
    flash=rows;
  }
  active=spawn(next);next=next==='T'?'O':'L';
  if(!valid(active)) {
    active=null;$('end-reason').setAttribute('text',record?'顶部没有空间。已刷新本地最高分。':'顶部没有空间放下新方块。');show('ended');
  } else render();
}
function apply(action){
  if(state==='ready'&&action==='start')return begin('sample');
  if(state==='ended'&&action==='retry')return begin();
  if(state==='paused'&&action==='resume')return show('playing');
  if(state==='paused'&&action==='abandon')return show('confirm');
  if(state==='confirm'&&action==='cancel-abandon')return show('paused');
  if(state==='confirm'&&action==='confirm-abandon')return menu();
  if(state!=='playing')return;
  if(action==='pause')return show('paused');
  if(!['left','right','down','rotate'].includes(action))return;
  flash=[];
  const dx=action==='left'?-1:action==='right'?1:0,dy=action==='down'?1:0;
  let moved={...active,x:active.x+dx,y:active.y+dy};
  if(action==='rotate'&&active.type!=='O') moved={...moved,cells:active.cells.map(([x,y])=>[2-y,x])};
  if(valid(moved))active=moved;
  else if(action==='down')return lock();
  render();
}
document.addEventListener('click-action',e=>apply(e.target.getAttribute('action')));
document.addEventListener('keydown',e=>{
  const map={ArrowLeft:'left',ArrowRight:'right',ArrowDown:'down',ArrowUp:'rotate',Escape:state==='playing'?'pause':state==='confirm'?'cancel-abandon':null};
  if(map[e.key]){e.preventDefault();apply(map[e.key]);}
});
function openFixture(){if(location.hash==='#clear')begin('clear');else if(location.hash==='#topout')begin('topout');else menu();}
window.addEventListener('hashchange',openFixture);
openFixture();

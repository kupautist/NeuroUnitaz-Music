let startTouch
document.addEventListener('touchstart',e=>{
 startTouch=null
 if(![0,3,1,4].includes(page)||e.touches.length!==1||e.target.closest('.strip,input,footer'))return
 const t=e.touches[0]
 if(t.clientX>24&&t.clientX<innerWidth-24)startTouch=[t.clientX,t.clientY,page]
},{passive:true})
document.addEventListener('touchend',e=>{
 const start=startTouch
 startTouch=null
 if(!start||page!==start[2])return
 const dx=e.changedTouches[0].clientX-start[0],dy=e.changedTouches[0].clientY-start[1]
 if(page===4){
  if(dy>80&&dy>Math.abs(dx)*1.5){if(e.cancelable)e.preventDefault();backDemo();return}
  if(Math.abs(dx)>=Math.max(58,innerWidth*.17)&&Math.abs(dx)>=Math.abs(dy)*1.5){if(e.cancelable)e.preventDefault();step(dx<0?1:-1);return}
  return
 }
 if(Math.abs(dx)<Math.max(58,innerWidth*.17)||Math.abs(dx)<Math.abs(dy)*1.6)return
 const pages=[0,3,1],next=pages[pages.indexOf(page)+(dx<0?1:-1)]
 if(next!==undefined){
  if(e.cancelable)e.preventDefault()
  tab(next)
  if(!matchMedia('(prefers-reduced-motion: reduce)').matches)$('main').animate([{transform:'translateX('+(dx<0?25:-25)+'%)',opacity:.45},{transform:'none',opacity:1}],{duration:210,easing:'ease-out'})
 }
},{passive:false})
document.addEventListener('touchcancel',()=>startTouch=null)
function positionCover(){
 const art=document.querySelector('.sleeve .artwork')
 if(!art)return
 const distance=Math.max(0,art.offsetHeight-document.querySelector('.caption').offsetHeight)
 art.firstElementChild.style.transform='translateY('+Math.min(scrollY*.6,distance*.68)+'px)'
}
window.addEventListener('scroll',positionCover,{passive:true})
window.addEventListener('resize',positionCover)

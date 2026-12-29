const waveCanvas=document.createElement('canvas')
waveCanvas.width=352
waveCanvas.height=198
const brush=waveCanvas.getContext('2d')
let frame=0, timerWave=null, sheets=[]
function paintWave(){
 const n=Math.floor(frame/45),local=frame%45
 function layer(index,f,opacity){
  const sheet=sheets[index]
  if(!sheet?.naturalWidth)return
  brush.globalAlpha=opacity
  brush.drawImage(sheet,(f%6)*352,Math.floor(f/6)*198,352,198,0,0,352,198)
 }
 layer(n,local+9,1)
 if(local>=36){
  const x=(local-35)/10
  layer((n+1)%5,local-36,x*x*(3-2*x))
 }
}
function syncWave(){
 clearInterval(timerWave)
 const hero=document.querySelector('.hero')
 if(!hero||document.hidden)return
 hero.prepend(waveCanvas)
 if(!sheets.length)sheets=[3,0,4,2,1].map(n=>{
  const sheet=new Image()
  sheet.onload=paintWave
  sheet.src='wave'+n+'.webp'
  return sheet
 })
 paintWave()
 if(playing)timerWave=setInterval(()=>{
  frame=(frame+1)%225
  paintWave()
 },1000/15)
}
document.addEventListener('visibilitychange',syncWave)


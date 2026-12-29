const $=s=>document.querySelector(s), icons={
home:'M3 10L12 3 21 10V21H15V14H9V21H3Z',search:'M18 10a8 8 0 1 1-16 0 8 8 0 1 1 16 0M16 16l6 6',top:'M4 20V11M12 20V4M20 20V8',lib:'M3 4v16M9 4v16M15 5l5 15',settings:'M3 7h5m4 0h9M3 17h10m4 0h4M8 5h4v4H8ZM13 15h4v4h-4Z',play:'M6 4L20 12 6 20Z',pause:'M6 5h3v14H6ZM15 5h3v14h-3Z',next:'M5 5l11 7-11 7ZM19 5v14',prev:'M19 5L8 12l11 7ZM5 5v14',heart:'M12 21L3 12C-2 4 7 0 12 7C17 0 26 4 21 12Z',arrow:'M5 12h14m-6-6 6 6-6 6',back:'M19 12H5m6-6-6 6 6 6',queue:'M3 6h18M3 12h18M3 18h10',plus:'M4 12h16M12 4v16'}
function icon(k,f=false){return '<svg viewBox="0 0 24 24" fill="'+(f||['play','pause','next','prev'].includes(k)?'currentColor':'none')+'" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="'+icons[k]+'"/></svg>'}
const albums=[['Заправка Кид 4','MAYOT','mayot-zapravka-4'],['Платина','Платина','platina-self'],['Money Counter Music','Scally Milano','scally-money-counter'],['Классика','Джон Гарик','john-garik-klassika'],['Sosa Muzik','Платина','platina-sosa-muzik']]
const songs=[['Сладких снов',1,387],['НЕО',0,321],['Money Counter',2,283],['Эгоист',3,245],['Салам',4,212],['Памятник',3,175],['Заправка',0,140],['Слово Стоп',3,81],['Синие мигалки',3,65],['Допинг',3,53]]
const files=typeof AudioLibrary==='undefined'?[]:JSON.parse(AudioLibrary.scan()),live=files.length>0
const esc=s=>String(s||'Без названия').replace(/&/g,'&amp;').replace(/</g,'&lt;').replace(/>/g,'&gt;')
if(live){
 albums.length=songs.length=0
 const groups=new Map()
 for(const r of files){
  if(!r[2]||r[2]==='<unknown>'||r[2].includes('Аудио доступно на vk.com')){
   r[2]=r[6]='Неизвестен';r[3]='Разобрать';r[4]='unsorted'
  }
 }

 for(let [id,t,artist,album,aid,ms,owner] of files){
 if(!owner&&/^(Download|Music|Telegram_MP3|Browser|Telegram|<unknown>)$/i.test(album)){
 aid='single'+id;album=t
 }
 if(!groups.has(aid)){groups.set(aid,albums.length);albums.push([esc(album),esc(artist),'neuro://covers.invalid/'+id,owner])}
 songs.push([esc(t),groups.get(aid),Number(localStorage['plays'+id]||0),id,esc(artist),Math.max(1,Math.floor(ms/1000))])
 }
}
const tabs=['Главная','Профиль','Топ','Медиатека'],all=songs.map((_,i)=>i),sources=['YouTube Music','SoundCloud','Яндекс Музыка','Spotify','Apple Music','Audius','Облако','Navidrome']
let waveActive=false
const waveName=['Газ','Погнали','Стартуем'][Math.floor(Math.random()*3)]
function waveToggle(){
 if(waveActive){toggle();return}
 waveActive=true
 shufflePlay()
}
let query='',sortBy=localStorage.sortBy||'plays',repeat=0,baseQueue=null,sleepEndAt=0,sleepOnEnd=false,showLyrics=false,lyricsCache='',lyricsId=-1,crossfadeSec=Number(localStorage.crossfade8||0)
const themePresets={
 light:{name:'Светлая',bg:'#f6f5f2',fg:'#111111',accent:'#111111',light:true},
 dark:{name:'Тёмная',bg:'#0d1011',fg:'#fafafa',accent:'#ffffff',light:false},
 pinkgreen:{name:'Розово-зелёный',bg:'#1b0e16',fg:'#ffd6eb',accent:'#39e58c',light:false},
 neon:{name:'Неон',bg:'#0b0c1a',fg:'#e8ecff',accent:'#00f5d4',light:false},
 ocean:{name:'Океан',bg:'#0a192f',fg:'#e6f1ff',accent:'#64ffda',light:false}
}
function isLightHex(hex){
 const n=parseInt(hex.slice(1),16)
 const r=(n>>16)&255,g=(n>>8)&255,b=n&255
 return (r*299+g*587+b*114)/1000>145
}
function applyTheme(){
 let cfg=themePresets.light
 try{if(localStorage.theme8)cfg=Object.assign({},cfg,JSON.parse(localStorage.theme8))}catch(e){}
 if(typeof document!=='undefined'&&document.documentElement&&document.documentElement.style){
  const s=document.documentElement.style
  const light=isLightHex(cfg.bg)
  s.setProperty('--bg',cfg.bg)
  s.setProperty('--fg',cfg.fg)
  s.setProperty('--accent',cfg.accent)
  s.setProperty('--accent-fg',isLightHex(cfg.accent)?'#111111':'#ffffff')
  s.setProperty('--muted',light?'#70706d':'#a7adb0')
  s.setProperty('--chip',light?'#e8e7e4':'#ffffff1a')
  s.setProperty('--mini-bg',light?'#121212':'#1b1e20')
  s.setProperty('--mini-fg','#ffffff')
  if(live&&typeof AudioLibrary!=='undefined'&&AudioLibrary.setThemeColor){
   AudioLibrary.setThemeColor(parseInt('ff'+cfg.bg.slice(1),16)|0,light)
  }
 }
}
function setPreset(key){
 const p=themePresets[key];if(!p)return
 localStorage.theme8=JSON.stringify({bg:p.bg,fg:p.fg,accent:p.accent})
 applyTheme();draw()
}
function setCustomColor(prop,val){
 let cfg={bg:'#f6f5f2',fg:'#111111',accent:'#111111'}
 try{if(localStorage.theme8)cfg=Object.assign(cfg,JSON.parse(localStorage.theme8))}catch(e){}
 cfg[prop]=val
 localStorage.theme8=JSON.stringify(cfg)
 applyTheme()
}
function setSleepTimer(mins){
 if(mins==='end'){sleepOnEnd=true;sleepEndAt=0;msg('Пауза в конце трека')}
 else if(mins>0){sleepOnEnd=false;sleepEndAt=Date.now()+mins*60000;msg('Таймер сна: '+mins+' мин')}
 else{sleepOnEnd=false;sleepEndAt=0;msg('Таймер сна выключен')}
 draw()
}
function sleepLabel(){
 if(sleepOnEnd)return 'В конце трека'
 if(sleepEndAt>Date.now())return Math.max(1,Math.ceil((sleepEndAt-Date.now())/60000))+' мин'
 return 'Выкл'
}
function toggleLyrics(){
 showLyrics=!showLyrics
 if(showLyrics&&live&&typeof AudioLibrary!=='undefined'&&AudioLibrary.getLyrics&&songs[cur][3]!==lyricsId){
  lyricsId=songs[cur][3]
  lyricsCache=AudioLibrary.getLyrics(lyricsId)||'Текст песни не найден (добавьте .lrc или тег USLT).'
 }else if(!live&&showLyrics){lyricsCache='Текст доступен для локальных треков на телефоне.'}
 draw()
}
function setEqEnabled(on){
 localStorage.eqOn=on?'1':'0'
 if(live&&AudioLibrary.setEq)AudioLibrary.setEq(on,localStorage.eqLevels||'[]')
 draw()
}
function setEqBand(idx,val){
 let lvls=[]
 try{lvls=JSON.parse(localStorage.eqLevels||'[]')}catch(e){}
 lvls[idx]=Number(val)
 localStorage.eqLevels=JSON.stringify(lvls)
 if(live&&AudioLibrary.setEq)AudioLibrary.setEq(localStorage.eqOn==='1',localStorage.eqLevels)
}
function setLoud(on,gain){
 localStorage.loudOn=on?'1':'0'
 if(gain!==undefined)localStorage.loudGain=String(gain)
 if(live&&AudioLibrary.setLoudness)AudioLibrary.setLoudness(on,Number(localStorage.loudGain||400))
 draw()
}
function setCrossfadeSec(val){
 crossfadeSec=Number(val);localStorage.crossfade8=String(crossfadeSec)
 if(live&&AudioLibrary.setCrossfade)AudioLibrary.setCrossfade(crossfadeSec)
}
function waveBody(){if(waveActive)go(5);else waveToggle()}
function score(a){return tracks[a].reduce((n,i)=>n+songs[i][2],0)}
function sortedAlbums(by='plays'){
 const counts=tracks.map((ids,a)=>by==='plays'?score(a):ids.length)
 return albums.map((_,a)=>a).sort((a,b)=>counts[b]-counts[a]||albums[a][0].localeCompare(albums[b][0],'ru'))
}
function match(text){return text.toLowerCase().includes(query.trim().toLowerCase())}
function results(){

 if(mode===1)return '<div class="strip">'+['По популярности','По числу треков'].map((t,i)=>btn('sortAlbums('+i+')',t,'chip '+((sortBy==='plays')===(i===0)?'on':''))).join('')+'</div><br>'+sortedAlbums(sortBy).filter(a=>match(albums[a].slice(0,2).join(' '))).map(a=>btn('go('+(10+a)+')',img(a)+'<span class="grow"><b>'+albums[a][0]+'</b><small>'+albums[a][1]+' · '+amount(tracks[a].length)+'</small></span><span class="num">▶ '+score(a)+'</span>','row')).join('')
 if(mode===2)return personList()
 if(mode===4)return more(7)
 return (mode===0?orderSwitch():'')+rows(libraryTracks())
}
function sortAlbums(i){localStorage.sortBy=sortBy=i?'size':'plays';draw()}
function findTracks(v){query=v;$('#hits').innerHTML=results()}
function albumsTab(){mode=1;query='';go(3)}
function mix(list){for(let i=list.length-1;i>0;i--){let j=Math.floor(Math.random()*(i+1));[list[i],list[j]]=[list[j],list[i]]}return list}
function shuffle(){
 if(baseQueue){queue=baseQueue;baseQueue=null}
 else{baseQueue=queue.slice();queue=[cur,...mix(queue.filter(i=>i!==cur))]}
 draw();msg(baseQueue?'Перемешивание включено':'Исходный порядок')
}
function cycle(){repeat=(repeat+1)%3;draw();msg(['Без повтора','Повтор очереди','Повтор трека'][repeat])}
function startCurrent(){sec=0;playing=true;begin();draw()}
function rankedTracks(){return all.slice().sort((i,j)=>songs[j][2]-songs[i][2])}

let page=0,stack=[],cur=0,playing=false,sec=0,likes=JSON.parse(localStorage.likes||'[0,3]'),mode=0,novel=Number(localStorage.novel||60),queue=all.slice(),timer,started=false
if(live)likes=all.filter(i=>localStorage['like'+songs[i][3]]==='yes')
function duration(){return songs[cur][5]||192}
function failed(){waveActive=false;playing=started=false;draw();msg('Не удалось открыть аудио')}
function ended(id){if(id===songs[cur][3]){if(sleepOnEnd){sleepOnEnd=false;playing=false;draw();msg('Таймер сна сработал');return}if(repeat===2)startCurrent();else step(1)}}
function credit(id){let s=songs.find(t=>t[3]===id);if(s){localStorage['plays'+id]=++s[2];log8.unshift([id,startAt||Date.now(),s[0],artist(songs.indexOf(s))]);localStorage.log8=JSON.stringify(log8);if([0,1,2].includes(page))draw()}}
function positionAt(id,pos,len){if(id===songs[cur][3]){songs[cur][5]=Math.floor(len/1000);sec=Math.floor(pos/1000);tick()}}
function begin(){if(live){startAt=Date.now();localStorage.lastSong=songs[cur][3];started=true;AudioLibrary.start(songs[cur][3],live?String(files[cur][1]):songs[cur][0],artist(cur).replaceAll('&amp;','&'))}}

const people=[],byKey=new Map(),credits=[],owners=[],tracks=albums.map(()=>[])
function splitNames(raw){
 return String(raw||'').normalize('NFKC').replace(/[\[(]\s*(?:feat(?:uring)?|ft|фит)\.?\s+([^)\]]+)[)\]]/gi,';$1')
 .split(/[,;、\x00]|\s+(?:feat(?:uring)?|ft|фит)\.?(?:\s+|$)|\s+[&+×/x]\s+/gi)
 .map(n=>n.trim().replace(/\s+/g,' ')).filter(n=>n&&n!=='<unknown>')
}
function register(name){
 name=name.replace(/^@(?=fortuna 812$)/i,"");let key=name.toLowerCase()
 if(!byKey.has(key)){byKey.set(key,people.length);people.push({name:esc(name),ids:[],releases:[]})}
 return byKey.get(key)
}
for(let i of all){
 let a=songs[i][1],names=splitNames(live?files[i][2]:albums[a][1])
 tracks[a].push(i)
 let match=String(live?files[i][1]:songs[i][0]).match(/(?:^|[\s(\[])(?:feat(?:uring)?|ft|фит)\.?\s+([^)\]]+)/i)
 if(match&&names[0]!=="Неизвестен")names.push(...splitNames(match[1]))
 if(!names.length)names=splitNames(albums[a][3])
 if(!names.length)names=['Неизвестен']
 credits[i]=[...new Set(names.map(register))]
 for(let k of credits[i])people[k].ids.push(i)
}
albums.forEach((album,a)=>{
 let ids=[...new Set(splitNames(album[3]).map(register))]
 if(!ids.length){
 let votes=new Map()
 for(let i of tracks[a])for(let k of credits[i])votes.set(k,(votes.get(k)||0)+1)
 ids=[[...votes.keys()].sort((x,y)=>votes.get(y)-votes.get(x))[0]]
 }
 owners[a]=ids
 album[1]=ids.map(k=>people[k].name).join(', ')
 for(let k of ids)people[k].releases.push(a)
})
function artist(i){return credits[i].map(k=>people[k].name).join(', ')}
function links(ids){return ids.map(k=>'<span class="link" role="link" onclick="event.stopPropagation();go('+(-1-k)+')">'+people[k].name+'</span>').join(', ')}
const portraits={"pyrokinesis": "p1106141235.jpg", "aikko": "p881292809.jpg", "вышел покурить": "p1425920787.jpg", "хаски": "p909146745.jpg", "inspace": "p1472358170.jpg", "масло черного тмина": "p1456123418.jpg", "sted.d": "p973617177.jpg", "дайте танк (!)": "p1230051303.jpg", "bollywoodfm": "p1216632796.jpg", "платина": "p1309211809.jpg", "mayot": "p1458525039.jpg", "scally milano": "p1553893857.jpg", "fendiglock": "p1454101799.jpg", "fortuna 812": "p1721933897.jpg", "джон гарик": "p1709201102.jpg", "tuborosho": "p1744375473.jpg", "anonymous ember": "p1726051975.jpg", "playingtheangel": "p1326844035.jpg", "элэм": "p1197896312.jpg", "найтивыход": "p1107109307.jpg", "sqwoz bab": "p1355396814.jpg", "katanacss": "p1465990668.jpg", "twitterboy": "p1568427503.jpg", "otnose": "p1351221742.jpg", "zygomaticus": "p1449276998.jpg", "reidenshi": "p1571496399.jpg"}
function portrait(p){
 const photo=portraits[p.name.toLowerCase()];if(photo)return '<img src="'+photo+'">'
 if(p.name.toLowerCase()==='zavet')return '<img src="zavet.jpg">'
 return img(p.releases[0]??songs[p.ids[0]][1])
}

function amount(n){return n+' '+(n%100>=11&&n%100<=14?'треков':n%10===1?'трек':[2,3,4].includes(n%10)?'трека':'треков')}
function banner(a,title,p){
 const art=p?portrait(p):img(a)
 return '<div class="sleeve"><div class="artwork">'+art+'</div><div class="caption"><h1>'+title+'</h1></div></div>'+btn('backDemo()',icon('back'),'returnBtn')
}
function release(a){
 let ids=tracks[a],time=ids.reduce((sum,i)=>sum+(songs[i][5]||192),0)
 return banner(a,albums[a][0])+'<div class="line"><div class="grow">'+links(owners[a])+'<p>'+amount(ids.length)+' · '+Math.floor(time/60)+' мин '+time%60+' сек</p></div>'+star(a,false)+btn('pick('+ids[0]+')',icon('play'),'circle')+'</div>'+
 ids.map((i,j)=>songRow(i,'<span class="num">'+(j+1)+'</span>','',false)).join('')
}
const fav=JSON.parse(localStorage.fav8||'[]'),lists=JSON.parse(localStorage.lists8||'[]'),log8=JSON.parse(localStorage.log8||'[]')
const idMap=new Map(all.map(i=>[songs[i][3]??i,i]))
const keyAlbum=a=>'album:'+albums[a][1]+'|'+albums[a][0],keyPerson=k=>'artist:'+people[k].name
const sortedOn=JSON.parse(localStorage.sorted8||'[true,false,true]')
let detail={type:0,k:0},away=0,previousPage=0,permutation=mix(all.slice()),personOrder=mix(people.map((_,k)=>k)),startAt=0
icons.user='M16 7a4 4 0 1 1-8 0 4 4 0 1 1 8 0M4 21v-2a8 6 0 0 1 16 0v2Z'
function navigation(){
 if(page!==1)editing=false
 if(previousPage===3&&page!==3)away=Date.now()
 if(page===3&&previousPage!==3){
  if(away&&Date.now()-away>=60000)query=''
  if(!stack.length){mix(permutation);mix(personOrder)}
  away=0
 }
 previousPage=page
}
function star(k,person){
 let key=person?keyPerson(k):keyAlbum(k)
 return btn('flipStar('+k+','+person+')',icon('heart',fav.includes(key)),'star')
}
function flipStar(k,person){
 let key=person?keyPerson(k):keyAlbum(k)
 if(fav.includes(key))fav.splice(fav.indexOf(key),1);else fav.push(key)
 localStorage.fav8=JSON.stringify(fav);draw()
}
function orderSwitch(){return btn('changeOrder()','По прослушиваниям · '+(sortedOn[mode]?'вкл':'выкл'),'chip sort '+(sortedOn[mode]?'on':''))}
function changeOrder(){
 sortedOn[mode]=!sortedOn[mode];localStorage.sorted8=JSON.stringify(sortedOn)
 if(!sortedOn[mode])mix(mode===0?permutation:personOrder)
 draw()
}
function libraryTracks(){return (mode===3?likes:sortedOn[0]?rankedTracks():permutation).filter(i=>match(songs[i][0]+' '+artist(i)+' '+albums[songs[i][1]][0]))}
function personList(){
 let count=people.map(p=>p.ids.reduce((s,i)=>s+songs[i][2],0))
 let order=sortedOn[2]?people.map((_,k)=>k).sort((a,b)=>count[b]-count[a]):personOrder
 return orderSwitch()+order.filter(k=>match(people[k].name)).map(k=>personCard(k,count[k])).join('')
}
function personCard(k,n){
 const p=people[k]
 return btn('go('+(-1-k)+')',portrait(p)+'<span class="grow"><b>'+p.name+'</b><small>'+amount(p.ids.length)+'</small></span>'+(n===undefined?'':'<span class="num">'+n+'</span>')+icon('arrow'),'row person')
}
function indicator(i){
 return playing&&i===cur?'<span class="meter"><i></i><i></i><i></i><i></i></span>':''
}
function songRow(i,prefix='',suffix='',cover=true){
 const hot=playing&&i===cur
 return btn('pick('+i+')',prefix+(cover?img(songs[i][1]):'')+info(i)+(suffix||(!hot?'<span class="num">'+clock(songs[i][5]||192)+'</span>':''))+indicator(i),'row'+(hot?' sounding':''))
}
function rows(ids,rank=false){
 return ids.map((i,j)=>songRow(i,rank?'<span class="num">'+String(j+1).padStart(2,'0')+'</span>':'',rank?'<b>'+songs[i][2]+'</b>':'')).join('')||'<p>Пока пусто</p>'
}
function artistData(k){
 const p=people[k],guest=[...new Set(p.ids.map(i=>songs[i][1]).filter(a=>!owners[a].includes(k)))]
 return [p.ids.slice().sort((i,j)=>songs[j][2]-songs[i][2]),p.releases,guest]
}
const titles8=['Популярные','Свои релизы','Участие','Любимые треки','Любимые альбомы','Любимые артисты','История','Плейлисты','В плейлист','Плейлист']
function more(type,k=0,label=titles8[type]){return btn('expand8('+type+','+k+')','<h2>'+label+'</h2>'+icon('arrow'),'line more')}
function expand8(type,k){let prev=detail;detail={type,k};go(9);stack[stack.length-1][2]=prev}
function profile(k){
 const p=people[k],sections=artistData(k),top=sections[0]
 return banner(p.releases[0]??songs[p.ids[0]][1],p.name,p)+'<div class="line"><p class="grow">'+amount(top.length)+' в медиатеке</p>'+star(k,true)+(top.length?btn('pick('+top[0]+')',icon('play'),'circle'):'')+'</div>'+
 sections.map((ids,t)=>ids.length?more(t,k)+(t?cards(ids):rows(ids.slice(0,5))):'').join('')
}
function grid(ids){return ids.length?cards(ids).replace('class="strip"','class="grid"'):'<p>Пока пусто</p>'}
function listenLog(limit){
 let prev='',html=''
 for(let [id,time,title,by] of log8.slice(0,limit)){
  let date=new Date(time),day=date.toLocaleDateString('ru-RU',{day:'numeric',month:'long',year:'numeric'})
  if(day!==prev){html+='<p class="date">'+day+'</p>';prev=day}
  let stamp='<span class="num">'+date.toLocaleTimeString('ru-RU',{hour:'2-digit',minute:'2-digit'})+'</span>'
  html+=idMap.has(id)?songRow(idMap.get(id),'',stamp):'<div class="row"><span class="grow"><b>'+title+'</b><small>'+by+'</small></span>'+stamp+'</div>'
 }
 return html||'<p>Здесь появятся новые прослушивания.</p>'
}
let editing=false
function saveNickname(){
 const value=$('#nick').value.trim()
 localStorage.nick8=value
 editing=false;draw()
}
function choosePicture(file){
 if(!file)return
 const url=URL.createObjectURL(file),image=new Image()
 image.onload=()=>{
  try{
   const size=Math.min(image.naturalWidth,image.naturalHeight)
   const canvas=document.createElement('canvas')
   canvas.width=canvas.height=384
   canvas.getContext('2d').drawImage(image,(image.naturalWidth-size)/2,(image.naturalHeight-size)/2,size,size,0,0,384,384)
   localStorage.pic8=canvas.toDataURL('image/jpeg',.9)
   draw()
  }catch(e){msg('Не удалось сохранить фото')}
  finally{URL.revokeObjectURL(url)}
 }
 image.onerror=()=>{URL.revokeObjectURL(url);msg('Не удалось прочитать фото')}
 image.src=url
}
function identity(){
 const image=localStorage.pic8?'<img alt="Аватар" src="'+localStorage.pic8+'">':icon('user')
 const edit=editing?'<input id="nick" placeholder="Твоё имя" maxlength="36" onkeydown="if(event.key===&quot;Enter&quot;)saveNickname()">'+btn('saveNickname()','Сохранить','chip on')+(localStorage.pic8?btn('delete localStorage.pic8;draw()','Убрать фото','removePic'):''):btn('editing=true;draw()','<strong>'+esc(localStorage.nick8||'Мой профиль')+'</strong><small>Изменить имя и фото</small>','nickname')
 return '<div class="identity"><label class="avatar">'+image+'<span>+</span><input type="file" accept="image/*" onchange="choosePicture(this.files[0])"></label><div class="grow">'+edit+'</div></div>'
}
function personal(){
 return identity()+[3,4,5,7].map(t=>more(t)).join('')+more(6,0,'Недавно слушали')+listenLog(10)
}
function listTracks(k){return lists[k].ids.filter(id=>idMap.has(id)).map(id=>idMap.get(id))}
function saveLists(){localStorage.lists8=JSON.stringify(lists);draw()}
function newList(){
 const name=$('#listName').value.trim()
 if(!name)return msg('Введи название')
 lists.push({name,ids:[]})
 if(detail.type===8)addTrack(lists.length-1);else saveLists()
}
function addTrack(k){
 let ids=lists[k].ids,id=songs[detail.k][3]??detail.k
 if(!ids.includes(id))ids.push(id)
 saveLists();backDemo();msg('Трек в плейлисте')
}
function detailView(){
 let {type:t,k}=detail
 if(t<3){const ids=artistData(k)[t];return '<h2>'+people[k].name+'</h2><br>'+(t?grid(ids):rows(ids))}
 if(t===3)return rows(likes)
 if(t===4)return grid(sortedAlbums().filter(a=>fav.includes(keyAlbum(a))))
 if(t===5)return people.map((p,i)=>fav.includes(keyPerson(i))?personCard(i):'').join('')||'<p>Пока пусто</p>'
 if(t===6)return listenLog()
 if(t===9)return '<h1>'+esc(lists[k].name)+'</h1>'+listTracks(k).map(i=>'<div class="row">'+songRow(i)+btn('remove8('+k+','+i+')','−','star')+'</div>').join('')
 return '<input id="listName" type="search" maxlength="60" placeholder="Название плейлиста">'+btn('newList()',t===8?'Создать и добавить':'Создать','chip on')+'<p>Добавляй треки через полный экран плеера.</p>'+lists.map((l,i)=>btn(t===8?'addTrack('+i+')':'expand8(9,'+i+')','<b class="grow">'+esc(l.name)+'</b>'+amount(l.ids.length),'row')).join('')
}
function remove8(k,i){lists[k].ids=lists[k].ids.filter(id=>id!==(songs[i][3]??i));saveLists()}


if(live&&idMap.has(Number(localStorage.lastSong)))cur=idMap.get(Number(localStorage.lastSong))

function msg(t){let a=$('aside');a.textContent=t;a.hidden=false;clearTimeout(timer);timer=setTimeout(()=>a.hidden=true,1900)}
function go(n){stack.push([page,scrollY,detail]);page=n;draw();scrollTo(0,(n<0||n>=10)?($(".artwork").offsetHeight||0):0);if(n<0&&typeof matchMedia!=='undefined'&&!matchMedia('(prefers-reduced-motion: reduce)').matches)$('main').animate([{transform:'translateX(42%)',opacity:.1},{transform:'translateX(0)',opacity:1}],{duration:320,easing:'ease-out'})}
function tab(n){stack=[];page=n;draw();scrollTo(0,(n<0||n>=10)?($(".artwork").offsetHeight||0):0);if(n<0&&typeof matchMedia!=='undefined'&&!matchMedia('(prefers-reduced-motion: reduce)').matches)$('main').animate([{transform:'translateX(42%)',opacity:.1},{transform:'translateX(0)',opacity:1}],{duration:320,easing:'ease-out'})}
function backDemo(){if(stack.length){let [n,y,prev]=stack.pop();if(prev)detail=prev;page=n;draw();scrollTo(0,y);return true}if(page){tab(0);return true}return false}
function btn(action,label,c=''){return '<button class="'+c+'" onclick="'+action+'">'+label+'</button>'}
function img(a,c=''){return '<img loading="lazy" onerror="this.onerror=null;this.src=\'disc.svg\'" class="'+c+'" src="'+albums[a][2]+(live?'':'.jpg')+'">'}
function info(i){return '<span class="grow"><b>'+songs[i][0]+'</b><small>'+artist(i)+'</small></span>'}

function cards(ids=albums.map((_,i)=>i)){return '<div class="strip">'+ids.map(i=>btn('go('+(10+i)+')',img(i)+'<b>'+albums[i][0]+'</b><small>'+albums[i][1]+'</small>','album')).join('')+'</div>'}
function line(t,n){return '<div class="line"><h2>'+t+'</h2>'+(n===undefined?'':btn('go('+n+')',icon('arrow')))+'</div>'}
function pick(i){
 if(i===cur&&started){toggle();return}
 if(page!==7&&page!==5){
  waveActive=false;baseQueue=null
  queue=page<0?artistData(-1-page)[0]:page>=10?tracks[page-10].slice():page===0||page===2?rankedTracks():page===3?libraryTracks():page===9&&detail.type===9?listTracks(detail.k):page===9&&detail.type===0?artistData(detail.k)[0]:page===9&&detail.type===3?likes.slice():all.slice()
 }
 if(!queue.includes(i))queue=all.slice()
 cur=i;startCurrent()
 
}
function step(d){
 let j=queue.indexOf(cur)+d
 if(j>=queue.length&&repeat===0){shufflePlay();return}
 cur=queue[(j+queue.length)%queue.length];startCurrent()
}
function toggle(){playing=!playing;if(live){if(!started)begin();else AudioLibrary.pause(!playing)}draw();if(!live&&playing)msg('Демо без звука')}
function like(){likes=likes.includes(cur)?likes.filter(i=>i!==cur):[cur,...likes];if(live)localStorage["like"+songs[cur][3]]=likes.includes(cur)?"yes":"no";else localStorage.likes=JSON.stringify(likes);draw()}
function clock(s){return Math.floor(s/60)+':'+String(s%60).padStart(2,'0')}
icons.gear='M10 2h4l.6 3 2 .9 2.7-1.3 2 3.5-2.2 2V14l2.2 2-2 3.5-2.7-1.3-2 .9L14 22h-4l-.6-3-2-.9-2.7 1.3-2-3.5 2.2-2V10L2.7 8l2-3.5 2.7 1.3 2-.9ZM15.5 12a3.5 3.5 0 1 1-7 0 3.5 3.5 0 1 1 7 0'
icons.shuffle='M3 6h2c6 0 7 12 13 12h3m-3-3 3 3-3 3M3 18h2q3 0 5-4m4-5q2-3 4-3h3m-3-3 3 3-3 3'
icons.repeat='M3 11V9q0-3 3-3h14l-3-3m0 6 3-3M21 13v2q0 3-3 3H4l3-3m0 6-3-3'

function draw(){
 navigation()
 const oldY=typeof window!=='undefined'?window.scrollY:0
document.body.className=page<0?'dark profile':page>=10?'dark':''
let a=songs[cur][1],play=icon(playing?'pause':'play'),ranked=all.slice().sort((i,j)=>songs[j][2]-songs[i][2])
let s='<header>'+(page>=4?btn('backDemo()',icon('back'))+'<span>'+({4:'Сейчас играет',5:'Настройки волны',6:'Настройки',7:'Очередь',8:'Добавить музыку',9:titles8[detail.type]}[page]||'Альбом')+'</span><span></span>':'<span>Нейроунитаз <em>Music</em></span>'+btn('go(6)',icon('gear')))+'</header>'
if(page===0||page===5){
 const active=waveActive&&playing
 const bars=Array.from({length:27},(_,i)=>'<i style="height:'+(5+25*Math.abs(Math.sin(i*.4)*Math.cos(i*1.3)))+'px;animation-duration:'+(360+i%7*65)+'ms;animation-delay:-'+i*79+'ms"></i>').join('')
 s+='<div class="hero'+(active?' moving':'')+'">'+btn(page?'waveToggle()':'waveBody()','<div class="bars">'+bars+'</div><strong>'+waveName+'</strong>','waveBody')+btn('waveToggle()',icon(active?'pause':'play'),'circle')+'</div>'
}
if(page===0&&!live)s+='<p>Демо без звука. Музыка не найдена. Проверь доступ к аудио в настройках приложения и перезапусти его.</p>'
if(page===0){
 let best=sortedAlbums().filter(a=>score(a)>0)
 s+=line('Топ альбомов',3).replace('go(3)','albumsTab()')+(best.length?cards(best.slice(0,12)):'<p>Здесь появятся альбомы после прослушивания.</p>')+line('Топ треков',2)+'<p>За всё время · прослушивания</p>'+rows(ranked.filter(i=>songs[i][2]>0),true)
}
if(page===1)s+=personal()
if(page===9)s+=detailView()
if(page===2)s+='<h1>Мой топ</h1><p>За всё время · '+(live?'С начала использования':'Пример статистики')+'</p>'+line('Треки')+'<small style="text-align:right">Прослушивания</small>'+rows(ranked,true)
if(page===3){
s+=line('Медиатека',8)+'<input id="query" type="search" placeholder="Поиск по медиатеке" oninput="findTracks(this.value)"><div class="strip">'+['Треки','Альбомы','Артисты','Любимые','Плейлисты'].map((t,i)=>btn('mode='+i+';draw()',t,'chip '+(i===mode?'on':''))).join('')+'</div><br><div id="hits">'+results()+'</div>'+line('Добавить по ссылке',8)}

if(page===4)s+=img(a,'big')+'<div class="line">'+btn('go('+(10+a)+')','<h2>'+songs[cur][0]+'</h2><small>'+links(credits[cur])+'</small>')+btn('like()',icon('heart',likes.includes(cur)))+'</div><input id="seek" type="range" max="'+duration()+'" value="'+sec+'" oninput="sec=+this.value;tick()" onchange="if(live)AudioLibrary.seek(sec*1000)"><div class="line" style="margin:0"><small id="time">'+clock(sec)+'</small><small>'+clock(duration())+'</small></div><div class="controls">'+btn('shuffle()',icon('shuffle'),baseQueue?'enabled':'muted')+btn('step(-1)',icon('prev'))+btn('toggle()',play,'circle')+btn('step(1)',icon('next'))+btn('cycle()',icon('repeat')+(repeat===2?'¹':''),repeat?'enabled':'muted')+'</div><div class="strip">'+btn('toggleLyrics()','Текст',showLyrics?'chip on':'chip')+btn('go(6)','Таймер: '+sleepLabel(),'chip')+btn('go(7)','Очередь','chip')+'</div>'+(showLyrics?'<div class="lyricsBox">'+esc(lyricsCache)+'</div>':'')+more(8,cur,'Добавить в плейлист')+line('Очередь',7)+'<p>'+(live?'На телефоне':'Демо без звука')+'</p>'
if(page===5)s+=line('Новая музыка')+'<input type="range" value="'+novel+'" oninput="localStorage.novel=novel=this.value;this.nextSibling.textContent=novel+\' %\'"><small>'+novel+' %</small><p>Сейчас треки перемешиваются случайно. Подборки появятся после подключения источников.</p>'+line('Дальше',7)+rows(queue.slice(queue.indexOf(cur)+1).concat(queue.slice(0,queue.indexOf(cur))).slice(0,4))
if(page===6){
 let cfg={bg:'#f6f5f2',fg:'#111111',accent:'#111111'}
 try{if(localStorage.theme8)cfg=Object.assign(cfg,JSON.parse(localStorage.theme8))}catch(e){}
 const eqInfo=live&&AudioLibrary.getEq?JSON.parse(AudioLibrary.getEq()):{supported:false}
 s+=btn('AudioLibrary.pin()','Добавить виджет на рабочий стол '+icon('plus'),'row')
  +line('Оформление')+'<div class="strip">'+Object.entries(themePresets).map(([k,p])=>btn('setPreset(\''+k+'\')',p.name,'chip '+(cfg.bg===p.bg&&cfg.accent===p.accent?'on':''))).join('')+'</div>'
  +'<div class="colorGrid"><label class="colorPick"><input type="color" value="'+cfg.bg+'" oninput="setCustomColor(\'bg\',this.value)">Фон</label><label class="colorPick"><input type="color" value="'+cfg.fg+'" oninput="setCustomColor(\'fg\',this.value)">Текст</label><label class="colorPick"><input type="color" value="'+cfg.accent+'" oninput="setCustomColor(\'accent\',this.value)">Акцент</label></div>'
  +line('Таймер сна')+'<p>Статус: '+sleepLabel()+'</p><div class="strip">'+[[0,'Выкл'],[15,'15 м'],[30,'30 м'],[45,'45 м'],[60,'60 м'],['end','Конец трека']].map(([v,lbl])=>btn('setSleepTimer('+JSON.stringify(v)+')',lbl,'chip')).join('')+'</div>'
  +line('Звук и эффекты')
  +'<p>Плавный переход (crossfade): <b>'+crossfadeSec+' сек</b></p><input type="range" min="0" max="8" value="'+crossfadeSec+'" oninput="setCrossfadeSec(this.value);this.previousSibling.firstElementChild.textContent=this.value+\' сек\'">'
  +btn('setLoud('+(localStorage.loudOn!=='1')+')','Нормализация громкости: '+(localStorage.loudOn==='1'?'вкл':'выкл'),'row')
  +(eqInfo.supported?(btn('setEqEnabled('+(localStorage.eqOn!=='1')+')','Эквалайзер: '+(localStorage.eqOn==='1'?'вкл':'выкл'),'row')
   +(localStorage.eqOn==='1'?eqInfo.freqs.map((f,idx)=>'<div class="eqBand"><span>'+f+' Hz</span><input type="range" min="'+eqInfo.min+'" max="'+eqInfo.max+'" value="'+eqInfo.levels[idx]+'" oninput="setEqBand('+idx+',this.value)"></div>').join(''):'')):'<p>Эквалайзер станет доступен после запуска трека на устройстве.</p>')
  +line('Настройки волны',5)+'<h1>Источники</h1><p>Пока это макет. Доступность бесплатного прослушивания зависит от сервиса.</p>'+['На телефоне',...sources].map(t=>btn('msg(\'Подключение пока недоступно\')','<b class="grow">'+t+'</b><small>Демо</small>'+icon('plus'),'row')).join('')
}
if(page===7)s+=queue.map((i,j)=>'<div class="row">'+songRow(i)+(j?btn('up('+j+')','↑ Выше'):'')+'</div>').join('')
if(page===8)s+='<h1>По ссылке</h1><input type="search" placeholder="Ссылка на трек или альбом">'+btn('msg(\'Загрузка пока недоступна\')','Добавить','chip on')+'<p>Демо · Ссылки никуда не отправляются</p>'
if(page>=10)s+=release(page-10)
if(page<0)s+=profile(-1-page)
const typed=$('#nick')?.value
$('main').innerHTML=s;if(page===1&&editing){$('#nick').value=typed??localStorage.nick8??'';$('#nick').focus()}if(page===3)$('#query').value=query;syncWave();scrollTo(0,oldY);if(typeof positionCover==="function")positionCover()
$('footer').hidden=page===4
$('footer').innerHTML='<div class="mini">'+btn('go(4)',img(a)+info(cur),'row grow')+btn('toggle()',play)+btn('step(1)',icon('next'))+'</div><nav>'+[0,3,1].map(i=>btn('tab('+i+')',icon(i===1?'user':i?'lib':'home')+tabs[i],page===i?'active':'')).join('')
+'</nav>'
}
function shufflePlay(){
 waveActive=true;baseQueue=null;queue=mix(all.slice())
 if(queue.length>1&&queue[0]===cur)queue.push(queue.shift())
 cur=queue[0];startCurrent()
}
function up(j){baseQueue=null;queue.splice(j-1,0,queue.splice(j,1)[0]);draw()}
function tick(){if($('#seek')){$('#seek').value=sec;$('#time').textContent=clock(sec)}}
setInterval(()=>{
 if(!live&&playing){if(++sec>=192)step(1);tick()}
 if(sleepEndAt&&Date.now()>=sleepEndAt){sleepEndAt=0;if(playing)toggle();msg('Таймер сна сработал')}
},1000)
applyTheme()
if(live&&typeof AudioLibrary!=='undefined'){
 if(AudioLibrary.setCrossfade&&crossfadeSec)AudioLibrary.setCrossfade(crossfadeSec)
 if(AudioLibrary.setEq&&localStorage.eqOn==='1')AudioLibrary.setEq(true,localStorage.eqLevels||'[]')
 if(AudioLibrary.setLoudness&&localStorage.loudOn==='1')AudioLibrary.setLoudness(true,Number(localStorage.loudGain||400))
}
draw()




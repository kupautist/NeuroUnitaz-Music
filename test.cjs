function syncWave(){}
const fs=require('fs'),assert=require('assert')
const rowsIn=JSON.parse(fs.readFileSync('../.music-tools/artist-links-inventory.json','utf8').replace(/^\uFEFF/,''))
const library=rowsIn.map((r,i)=>[i,r.title,r.artist,r.path.split('/')[1],r.path.split('/').slice(0,2).join('/'),90000,r.album_artist])
for(let artist of ['FORTUNA 812; Юпи','elox1m, FORTUNA 812','fortuna 812 feat. madk1d','FORTUNA 812 (ft. xha_oc)'])library.push([library.length,'song',artist,'test','test',120000,'FORTUNA 812'])
const document={body:{},querySelector:()=>({})},localStorage={},scrollY=0,scrollTo=()=>{},setInterval=()=>{},AudioLibrary={scan:()=>JSON.stringify(library),start(){},pause(){}}
eval(fs.readFileSync('assets/app.js','utf8')+`
waveBody();assert(playing&&waveActive&&page===0);let q=queue;waveToggle();assert(!playing);waveBody();assert.equal(page,5);backDemo();waveToggle();assert(playing&&queue===q);tab(0);let k=byKey.get("fortuna 812")
assert(people[k].ids.length>=4)
assert.equal(people.filter(p=>/fortuna 812/i.test(p.name)).length,1)
assert.deepEqual(splitNames("A, B; C feat. D & E (ft. F)"),["A","B","C","D","E","F"])
assert(credits.slice(-4).every(ids=>ids.includes(k)&&ids.length===2))
for(let n of [0,1,2,3,4,5,6,7,8,10,-1-k]){go(n);backDemo()}
mode=2;tab(3);go(-1-k);pick(people[k].ids[0]);assert(queue.includes(cur))
albums.forEach((_,i)=>release(i));people.forEach((_,i)=>profile(i))
go(10);pick(tracks[0].at(-1));repeat=2;const last=cur;ended(songs[cur][3]);assert.equal(cur,last)
repeat=1;ended(songs[cur][3]);assert.equal(cur,tracks[0][0])
repeat=0;cur=last;ended(songs[cur][3]);assert(waveActive&&playing&&queue.length===all.length)
mode=1;tab(3);sortAlbums(1);assert.equal(tracks[sortedAlbums("size")[0]].length,Math.max(...tracks.map(a=>a.length)))
tab(3);mode=0;query='old';tab(1);away-=61000;tab(3);assert.equal(query,'')
tab(0);pick(2);assert.equal(page,0);assert(rows([2]).includes('sounding'));credit(songs[2][3]);assert.equal(log8.length,1)
go(-1-k);expand8(0,k);assert.equal(page,9);backDemo();assert.equal(page,-1-k)
expand8(1,k);backDemo();expand8(2,k);backDemo();flipStar(k,true)
tab(1);for(let t of [3,4,5,6,7]){expand8(t,0);backDemo()}
lists.push({name:'set',ids:[songs[2][3]]});expand8(9,0);assert.deepEqual(listTracks(0),[2])
console.log(files.length,albums.length,people.length,people[k].ids.length)
`)






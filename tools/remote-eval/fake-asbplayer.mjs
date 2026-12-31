// Stands in for asbplayer (the dsm-remote fork) to test Remote control without a browser: answers the
// same JSON-RPC, keeps a clock and logs every command. Its recordings fail like a DRM-protected video.
// node fake-asbplayer.mjs ws://<device>:8766/ws/<token> <seconds>
import {readFileSync} from 'node:fs';
const [,, url, secs] = process.argv;
let pos=20000, at=Date.now(), paused=false, vis=true, cards={};
const now=()=>paused?pos:pos+Date.now()-at;
const set=p=>{pos=p;at=Date.now()};
const T=['もう春ですね。','昨日は雨が降っていました。','彼女は何も言わずに部屋を出て行った。','そんなことを言われても困ります。','（電話が鳴る）','お母さん、早く起きてください！','この町には三十年も住んでいるけど、こんなに静かな夜は初めてだ。','歯がゆい思いをしている。'];
const subs=Array.from({length:80},(_,i)=>({text:T[i%T.length],start:3000*i+1000,end:3000*i+3500,track:0}));
const ws=new WebSocket(url);
const h={
 'rpc.discover':()=>({methods:['get-bound-media','get-subtitles','get-playback-state','seek-timestamp','mine-subtitle','get-mining-history','set-playback-state','set-subtitles-visible'].map(name=>({name}))}),
 'get-bound-media':()=>({media:[{id:'m1',type:'streaming',title:'The Makanai: Cooking for the Maiko House | Netflix',loadedSubtitles:[{trackNumber:0,fileName:'makanai-s01e01.ja.srt'}],active:true}]}),
 'get-subtitles':()=>({subtitles:subs}),
 'get-playback-state':()=>({playbackState:{currentTimeMs:now(),paused,playbackRate:1,subtitlesRevision:1,subtitlesVisible:vis,sampledAt:Date.now()}}),
 'seek-timestamp':p=>{set(p.timestamp*1000);return{}},
 'set-playback-state':p=>{set(now());paused=p.paused;return{}},
 'set-subtitles-visible':p=>{vis=p.visible;return{}},
 'mine-subtitle':p=>{cards[p.asbplayerCardId]=Date.now()+1500;return{published:true}},
 'get-mining-history':p=>{const id=p.filter.cardIds[0];return{cards:Date.now()>cards[id]?[{id,subtitle:subs[0],audio:{base64:'',extension:'webm',error:1},image:{base64:'',extension:'jpeg',error:1}}]:[]}}};
const poll=new Set(['get-playback-state','get-bound-media','get-mining-history']);
ws.onopen=()=>{console.log('open');ws.send('PING')};
ws.onclose=e=>console.log('close',e.code); ws.onerror=()=>console.log('error');
ws.onmessage=e=>{ if(e.data==='PONG'){console.log('pong');return} const r=JSON.parse(e.data); if(!poll.has(r.method))console.log(r.method,JSON.stringify(r.params)); ws.send(JSON.stringify({jsonrpc:'2.0',id:r.id,result:h[r.method](r.params)}))};
setInterval(()=>ws.readyState===1&&ws.send('PING'),10000); setTimeout(()=>process.exit(),secs*1000);

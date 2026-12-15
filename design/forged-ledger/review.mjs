// Optional local review tool. Requires Chrome running with --remote-debugging-port=9334.
// Uses only Node's built-ins. Screenshots are written to this concept's previews/ folder.
import {writeFile, mkdir} from 'node:fs/promises';
import {fileURLToPath, pathToFileURL} from 'node:url';
import path from 'node:path';
const directory = path.dirname(fileURLToPath(import.meta.url));
const pages = await (await fetch('http://127.0.0.1:9334/json')).json();
const page = pages.find(p=>p.type==='page');
if(!page) throw new Error('No Chrome page available');
const socket = new WebSocket(page.webSocketDebuggerUrl);
await new Promise((resolve,reject)=>{socket.onopen=resolve;socket.onerror=reject;});
const pending = new Map(); let sequence=0;
socket.onmessage=({data})=>{const message=JSON.parse(data);if(pending.has(message.id)){const {resolve,reject}=pending.get(message.id);pending.delete(message.id);message.error?reject(message.error):resolve(message.result);}};
function send(method,params={}){return new Promise((resolve,reject)=>{const id=++sequence;pending.set(id,{resolve,reject});socket.send(JSON.stringify({id,method,params}));});}
async function evaluate(expression){const result=await send('Runtime.evaluate',{expression,returnByValue:true,awaitPromise:true});if(result.exceptionDetails)throw new Error(JSON.stringify(result.exceptionDetails));return result.result.value;}
async function viewport(width,height=1000){await send('Emulation.setDeviceMetricsOverride',{width,height,deviceScaleFactor:1,mobile:false});}
async function capture(name){await evaluate('document.fonts.ready');await new Promise(r=>setTimeout(r,150));const {data}=await send('Page.captureScreenshot',{format:'png',captureBeyondViewport:true});await writeFile(path.join(directory,'previews',`${name}.png`),Buffer.from(data,'base64'));}
const failures=[];
const check=(condition,label)=>{if(!condition)failures.push(label);};
try{
  await send('Page.enable');await send('Runtime.enable');await viewport(1440);
  await send('Page.navigate',{url:pathToFileURL(path.join(directory,'index.html')).href});
  for(let i=0;i<30;i++){if(await evaluate('document.readyState === "complete" && !!document.querySelector(".skill-node")'))break;await new Promise(r=>setTimeout(r,100));}
  await mkdir(path.join(directory,'previews'),{recursive:true});
  if(!await evaluate('!!document.querySelector(".skill-node")')) {
    console.log(await evaluate('({url:location.href,text:document.body.innerText,script:typeof NATIVE})'));
    console.log(await evaluate('render()'));
  }
  check(await evaluate('document.querySelectorAll(".skill-node").length===13'),'13 native Warrior nodes');
  check(await evaluate('skillPoints()===6'),'Initial points');
  await evaluate('document.querySelector("[data-action=invest]").click()');
  check(await evaluate('skillPoints()===5 && state.skills[0][1]===8'),'Invest selected skill');
  await evaluate('document.querySelector("[data-action=refund]").click()');
  check(await evaluate('skillPoints()===6 && !pending()'),'Refund draft only');
  await evaluate('document.querySelector(\'[data-node="1,1"]\').click()');
  check(await evaluate('skillPoints()===5'),'Native single-click allocation');
  await evaluate('document.querySelector(\'[data-node="1,1"]\').dispatchEvent(new MouseEvent("contextmenu",{bubbles:true,cancelable:true}))');
  check(await evaluate('skillPoints()===6'),'Native right-click draft refund');
  await evaluate('document.querySelector(\'[data-node="1,1"]\').dispatchEvent(new WheelEvent("wheel",{bubbles:true,cancelable:true,deltaY:-100}))');
  check(await evaluate('skillPoints()===5'),'Native wheel allocation');
  await evaluate('document.querySelector("#reset").click()');
  await evaluate('state.selected=[1,4];render()');
  check(await evaluate('document.querySelector("[data-action=invest]").disabled'),'Locked ultimate disabled');
  await evaluate('document.querySelector("#reset").click()');
  await capture('01-skills');
  await evaluate('document.querySelector("[data-page=combat]").click();document.querySelector(\'[data-stat="0,1"]\').click()');
  check(await evaluate('statPoints()===2 && state.stats[0]===10'),'Stat allocation');
  await evaluate('document.querySelector(\'[data-stat="0,-1"]\').click()');
  check(await evaluate('statPoints()===3 && !pending()'),'Stat undo');
  await capture('02-combat');
  await evaluate('document.querySelector("[data-page=city]").click()');
  await capture('03-city');
  await evaluate('document.querySelector("[data-city=disband]").click()');
  check(await evaluate('document.querySelector("#modal").open'),'City confirmation preview');
  await evaluate('document.querySelector("#modal").close();document.querySelector("[data-page=journal]").click()');
  await capture('04-journal');
  await evaluate('document.querySelector(\'[data-quest-page="1"]\').click()');
  check(await evaluate('document.querySelector(".pagination").textContent.includes("Page 2")'),'Quest pagination');
  await evaluate('document.querySelector(\'[data-quest="3"]\').click()');
  check(await evaluate('state.accepted[3]'),'Quest accept action');
  await evaluate('document.querySelector("[data-journal=xp]").click();document.querySelector("[data-claim=quest]").click()');
  check(await evaluate('document.querySelector("[data-claim=quest]").disabled'),'XP claim action');
  await capture('08-xp-journal');
  await evaluate('state.page="creation";state.creationStep=2;render()');
  check(await evaluate('document.querySelectorAll("[data-zone]").length===18'),'18 native start zones');
  await capture('05-creation');
  await evaluate('state.creationStep=0;render();document.querySelector("#height-input").value="140";document.querySelector(\'[data-step="1"]\').click()');
  check(await evaluate('state.creationStep===0'),'Creation height validation');
  await evaluate('document.querySelector("#reset").click();document.querySelector("[data-action=invest]").click();document.querySelector("#save").click()');
  check(await evaluate('state.closed && !pending() && state.savedSkills[0][1]===8'),'Close commits local draft');
  await evaluate('document.querySelector("#reset").click()');
  const layout=[];
  for(const width of [1440,900,640,480,360,320]){
    await viewport(width,1000);
    for(const lang of ['en','bg'])for(const section of ['skills','combat','city','journal','creation']){
      await evaluate(`state.page=${JSON.stringify(section)};state.lang=${JSON.stringify(lang)};state.creationStep=2;render()`);
      await evaluate(`Promise.all([...document.images].map(image=>image.decode().catch(()=>{})))`);
      const result=await evaluate(`({overflow:document.documentElement.scrollWidth>innerWidth,broken:[...document.querySelectorAll('img')].filter(i=>!i.complete||!i.naturalWidth).map(i=>i.src),outside:[...document.querySelectorAll('#workspace button')].filter(e=>{const r=e.getBoundingClientRect(),p=document.querySelector('#workspace').getBoundingClientRect();return r.right>p.right+1||r.left<p.left-1}).map(e=>e.textContent)})`);
      check(!result.overflow,`${width}/${lang}/${section}: page overflow`);
      check(!result.outside.length,`${width}/${lang}/${section}: controls outside content: ${result.outside}`);
      check(!result.broken.length,`${width}/${lang}/${section}: missing art`);
      layout.push({width,lang,section,...result});
    }
  }
  await viewport(640,1000);await evaluate('state.page="skills";state.lang="en";render()');await capture('06-compact-browser');
  await viewport(1440);await evaluate('state.lang="bg";render()');await capture('07-bulgarian-skills');
  await evaluate('document.querySelector("#reset").click()');
  const report={checks:'Native node count, draft allocation/refund, click/right-click/wheel shortcuts, locks, stats, confirmations, journal paging, quest acceptance, XP claims, zone count, field validation, save-on-close; browser bounds and image loading.',browserWidths:[1440,900,640,480,360,320],layoutCases:layout.length,failures,limitation:'Browser checks do not establish native 320×240 GUI-pixel parity. Minecraft font, narration, server state, and GUI-scale audit remain required.'};
  await writeFile(path.join(directory,'previews','review.json'),JSON.stringify(report,null,2)+'\n');
  console.log(JSON.stringify(report,null,2));
  if(failures.length)process.exitCode=1;
}finally{socket.close();}

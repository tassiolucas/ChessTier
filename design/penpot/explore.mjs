import http from 'node:http'; import fs from 'node:fs'; import path from 'node:path';
import puppeteer from 'puppeteer-core';
const SRC=process.argv[2];
const srv=http.createServer((q,r)=>{const p=path.join(SRC,decodeURIComponent(q.url.split('?')[0]));fs.readFile(p,(e,d)=>{if(e){r.writeHead(404);r.end();}else{r.writeHead(200,{'content-type':{'.html':'text/html','.js':'text/javascript','.png':'image/png','.svg':'image/svg+xml'}[path.extname(p)]||'application/octet-stream'});r.end(d);}})}).listen(0);
const port=srv.address().port;
const b=await puppeteer.launch({executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true});
for(const f of fs.readdirSync(SRC).filter(f=>f.endsWith('.dc.html'))){
 const pg=await b.newPage(); await pg.setViewport({width:1400,height:900});
 await pg.goto(`http://localhost:${port}/${encodeURIComponent(f)}`,{waitUntil:'networkidle0'}); await new Promise(r=>setTimeout(r,2500));
 const info=await pg.evaluate(()=>({cards:document.querySelectorAll('.dv-card').length,
  labels:[...document.querySelectorAll('.dv-olabel')].map(e=>e.textContent.trim()).slice(0,40),
  imports:[...document.querySelectorAll('dc-import')].map(e=>e.outerHTML.slice(0,80)+' kids='+e.children.length+' shadow='+!!e.shadowRoot),
  slots:[...document.querySelectorAll('image-slot')].length, slotsShadow:[...document.querySelectorAll('image-slot')].map(e=>(e.getAttribute('placeholder')||'')+'|'+(e.getAttribute('src')||'')+'|'+!!e.shadowRoot).slice(0,5),
  screens:[...document.querySelectorAll('[data-screen-label]')].map(e=>e.dataset.screenLabel+' '+e.offsetWidth+'x'+e.offsetHeight),
  card0:document.querySelector('.dv-card')?.parentElement.outerHTML.slice(0,600)}));
 console.log(f, JSON.stringify(info,null,1)); await pg.close();}
await b.close(); srv.close();

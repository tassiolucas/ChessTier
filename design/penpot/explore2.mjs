import http from 'node:http'; import fs from 'node:fs'; import path from 'node:path';
import puppeteer from 'puppeteer-core';
const SRC=process.argv[2];
const srv=http.createServer((q,r)=>{const p=path.join(SRC,decodeURIComponent(q.url.split('?')[0]));fs.readFile(p,(e,d)=>{if(e){r.writeHead(404);r.end();}else{r.writeHead(200,{'content-type':{'.html':'text/html','.js':'text/javascript','.png':'image/png'}[path.extname(p)]||'application/octet-stream'});r.end(d);}})}).listen(0);
const b=await puppeteer.launch({executablePath:'C:/Program Files/Google/Chrome/Application/chrome.exe',headless:true});
const pg=await b.newPage(); await pg.setViewport({width:1400,height:900});
await pg.goto(`http://localhost:${srv.address().port}/${encodeURIComponent('Chess Tier Design System.dc.html')}`,{waitUntil:'networkidle0'}); await new Promise(r=>setTimeout(r,2500));
console.log(JSON.stringify(await pg.evaluate(()=>{ return [...document.querySelectorAll("image-slot")].map(e=>{const f=e.shadowRoot.querySelector(".frame");const im=[...e.shadowRoot.querySelectorAll("img")].map(i=>i.className+":"+i.src.slice(-50)+":"+i.naturalWidth+":"+i.style.cssText.slice(0,120));return e.id+" cls="+(f?.className)+" host="+e.className+" ph="+e.getAttribute("placeholder")+" "+im.join(" | ")}); /*
 const opts=[...document.querySelectorAll('.dv-opt')];
 const out={opts:opts.length,nocard:opts.filter(o=>!o.querySelector('.dv-card')).map(o=>o.id+':'+o.innerHTML.slice(0,200)),
  multi:opts.filter(o=>o.querySelectorAll('.dv-card').length>1).map(o=>o.id),
  turns:[...document.querySelectorAll('section.dv-turn')].map(s=>s.querySelector('.dv-tname')?.textContent.slice(0,60)+' '+s.querySelectorAll('.dv-card').length)};
 const s=[...document.querySelectorAll('image-slot')];
 out.slot=s.slice(0,3).map(e=>({attrs:[...e.attributes].map(a=>a.name+'='+a.value.slice(0,60)),sh:e.shadowRoot.innerHTML.slice(0,900),w:e.offsetWidth,h:e.offsetHeight}));
 out.slotImgs=s.map(e=>e.shadowRoot.querySelectorAll('img').length+'/'+(e.getAttribute('src')||'-')).join(',');
 return out;*/}),null,1).slice(0,6000));
await b.close(); srv.close();

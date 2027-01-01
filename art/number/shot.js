const {chromium}=require('playwright'),http=require('http'),fs=require('fs'),path=require('path');const root=__dirname,ty={'.html':'text/html','.js':'text/javascript','.json':'application/json','.jpg':'image/jpeg','.png':'image/png'};
const s=http.createServer((q,r)=>{const f=path.join(root,q.url.split('?')[0]);fs.readFile(f,(e,d)=>{r.writeHead(e?404:200,{'content-type':ty[path.extname(f)]||'text/plain'});r.end(d)})}).listen(0,async()=>{
const b=await chromium.launch({args:['--use-gl=angle','--use-angle=swiftshader','--enable-unsafe-swiftshader']});
await Promise.all(process.argv.slice(3).map(async a=>{const p=await b.newPage({viewport:{width:+process.argv[2],height:process.argv[2]*9/16}});p.on('pageerror',e=>console.log(a,e.message));p.on('console',m=>m.type()==='error'&&console.log(a,m.text()));
await p.goto(`http://127.0.0.1:${s.address().port}/scene.html?w=${process.argv[2]}&${a}`);await p.waitForFunction(()=>document.title==='done',null,{timeout:150000});
const d=await p.evaluate(()=>document.querySelector('canvas').toDataURL('image/png'));fs.writeFileSync('out_'+a.replace(/[^a-zA-Z0-9.-]/g,'_')+'.png',Buffer.from(d.split(',')[1],'base64'))}));await b.close();s.close()});

import fs from 'node:fs';
import vm from 'node:vm';
import path from 'node:path';
import {createHash} from 'node:crypto';
const dir=path.resolve('dist/liquid-cast');
if(!fs.existsSync(dir))throw Error('Missing Liquid Cast iOS output');
const files=['index.html','app.css','app.js','config.js','sw.js','manifest.webmanifest','icon.svg','apple-touch-icon.png','receiver.html','receiver.js'];
for(const f of ['app.js','sw.js','receiver.js','config.js'])new vm.Script(fs.readFileSync(path.join(dir,f),'utf8'),{filename:f});
const hash=createHash('sha256');
for(const f of files)hash.update(f).update(fs.readFileSync(path.join(dir,f)));
const version='ios-'+hash.digest('hex').slice(0,16);
for(const f of ['app.js','sw.js']){const p=path.join(dir,f),s=fs.readFileSync(p,'utf8');if(!s.includes('ios-1.0.0'))throw Error('Missing Liquid Cast version marker: '+f);fs.writeFileSync(p,s.replaceAll('ios-1.0.0',version))}
fs.writeFileSync(path.join(dir,'release.json'),JSON.stringify({version,notes:'Liquid Cast iPhone release'}));
console.log('Liquid Cast iOS release '+version);

// Lists which Devanagari code points a given file is missing, and checks the English-loanword set (ऑ ॉ ॅ …) separately.
// Usage: node tools/font-missing.mjs
import { readFileSync, readdirSync } from 'node:fs';
import { brotliDecompressSync } from 'node:zlib';
import { join, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
const dir = join(dirname(fileURLToPath(import.meta.url)), '..', 'fonts');
const KN=['cmap','head','hhea','hmtx','maxp','name','OS/2','post','cvt ','fpgm','glyf','loca','prep','CFF ','VORG','EBDT','EBLC','gasp','hdmx','kern','LTSH','PCLT','VDMX','vhea','vmtx','BASE','GDEF','GPOS','GSUB'];
function cps(buf){const n=buf.readUInt16BE(12),cl=buf.readUInt32BE(20);let p=48;const es=[];const b128=()=>{let v=0;for(let i=0;i<5;i++){const b=buf[p++];v=(v<<7)|(b&127);if(!(b&128))return v>>>0}};
 for(let i=0;i<n;i++){const f=buf[p++];let t=f&63;const tv=f>>6;if(t===63){t=buf.toString('latin1',p,p+4);p+=4}else t=KN[t]||('#'+t);const o=b128();let l=o;if((t==='glyf'||t==='loca')?tv===0:tv!==0)l=b128();es.push({t,l})}
 const d=brotliDecompressSync(buf.subarray(p,p+cl));let off=0,cm;for(const e of es){if(e.t==='cmap')cm=d.subarray(off,off+e.l);off+=e.l}
 const nr=cm.readUInt16BE(2);let rec;for(let i=0;i<nr;i++){const r={pid:cm.readUInt16BE(4+i*8),eid:cm.readUInt16BE(6+i*8),off:cm.readUInt32BE(8+i*8)};if(!rec||(r.pid===3&&r.eid>=(rec.eid)))rec=r}
 const o=rec.off,f=cm.readUInt16BE(o),s=new Set();if(f===4){const sx=cm.readUInt16BE(o+6),sg=sx/2,eO=o+14,sO=eO+sx+2,dO=sO+sx,rO=dO+sx;for(let k=0;k<sg;k++){const e=cm.readUInt16BE(eO+k*2),st=cm.readUInt16BE(sO+k*2),ro=cm.readUInt16BE(rO+k*2);for(let c=st;c<=e&&c<65535;c++){if(!ro)s.add(c);else if(cm.readUInt16BE(rO+k*2+ro+(c-st)*2))s.add(c)}}}
 else if(f===12){const g=cm.readUInt32BE(o+12);for(let k=0;k<g;k++){const a=cm.readUInt32BE(o+16+k*12),b=cm.readUInt32BE(o+20+k*12);for(let c=a;c<=b;c++)s.add(c)}}return s}
const hex=c=>'U+'+c.toString(16).toUpperCase().padStart(4,'0');
const LOAN={'ऑ':0x911,'ॉ':0x949,'ॅ':0x945,'ऍ':0x90d,'ॐ':0x950};
const names={0x904:'ऄ',0x90d:'ऍ',0x90e:'ऎ',0x911:'ऑ',0x912:'ऒ',0x929:'ऩ',0x931:'ऱ',0x934:'ऴ',0x945:'ॅ',0x946:'ॆ',0x949:'ॉ',0x94a:'ॊ',0x94b:'ो',0x94c:'ौ',0x93a:'ऺ',0x93b:'ऻ'};
for(const f of readdirSync(dir).filter(n=>/devanagari/.test(n)&&/400-normal|600/.test(n)).sort()){
 const s=cps(readFileSync(join(dir,f)));const miss=[];for(let c=0x900;c<=0x97f;c++)if(!s.has(c))miss.push(c);
 const loan=Object.entries(LOAN).filter(([g,c])=>!s.has(c)).map(([g])=>g);
 console.log(f.replace('.woff2',''));
 console.log('  missing in U+0900–097F:',miss.length,'→',miss.map(c=>hex(c)+(names[c]?'('+names[c]+')':'')).join(' ')||'none');
 console.log('  English-loanword signs missing (ऑ ॉ ॅ ऍ ॐ):',loan.join(' ')||'none');
}

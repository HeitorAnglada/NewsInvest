// Extrai da página atual o exemplo e o conteúdo da aba Aprender.
const fs=require('fs'),L=fs.readFileSync(process.argv[2],'utf8').split('\n');
const a=L.findIndex(l=>l.startsWith('const s=(...k)')),b=L.findIndex(l=>l.startsWith('let own=[]')),c=L.findIndex(l=>l.startsWith('const LK=')),d=L.findIndex(l=>l.startsWith('function aprender'));
const x=new Function(L.slice(a,b).join('\n')+'\n'+L.slice(c,d).filter(l=>!l.startsWith('let ')).join('\n')+'\nreturn {LK,AULA,PASSO,CASO}')();
fs.writeFileSync(process.argv[3],'window.CONTEUDO='+JSON.stringify(x));

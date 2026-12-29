const fs=require('fs'), ts=require('typescript'), React=require('react')
function renderModule(file, imports={}) {
 const source=fs.readFileSync(file,'utf8')
 const js=ts.transpileModule(source,{compilerOptions:{jsx:ts.JsxEmit.ReactJSX,module:ts.ModuleKind.CommonJS,target:ts.ScriptTarget.ES2020,esModuleInterop:true}}).outputText
 const out={}
 new Function('exports','require',js)(out,key=>imports[key]||require(key))
 return out
}
const {default:Home}=renderModule('src/app/page.tsx',{
 'next/link':'a','next/navigation':{useRouter:()=>({})},
 '@/lib/auth-context':{useAuth:()=>({isLoading:false,isAuthenticated:false})},
 '@/components/ui/button':renderModule('src/components/ui/button.tsx'),
 '@/components/ui/card':renderModule('src/components/ui/card.tsx')
})
const html=require('react-dom/server').renderToStaticMarkup(React.createElement(Home))
 .replace(/<footer[\s\S]*<\/footer>/,'')
 .replace(/<a href="\/auth\/login">.*?<\/a>/,'')
 .replaceAll('/auth/register','#demo').replace(/Get Started Free|Get Started|Start Free/g,'Try demo')
 .replace(/<button([^>]*)>Learn More<\/button>/,'<a$1 href="#features">Learn More</a>')
 .replace('<div class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4','<div id="features" style="scroll-margin-top:100px" class="grid grid-cols-1 md:grid-cols-2 lg:grid-cols-4')
 .replace(/<div class="bg-gradient-to-r from-primary-600 to-primary-700 rounded-2xl[\s\S]*$/ ,fs.readFileSync('demo.html','utf8')+'</div></div>')
if(!html.includes('id="demo"')) throw Error('Missing demo')
fs.mkdirSync('out',{recursive:true})
fs.writeFileSync('out/index.html','<!doctype html><html lang="en"><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1"><title>MemoryTrust | Interactive preview</title><link rel="stylesheet" href="/style.css"><body>'+html+'</body></html>')

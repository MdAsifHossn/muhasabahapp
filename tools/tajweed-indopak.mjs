/*
 * Moves the quran.com tajweed rules (written on its Uthmani text) onto the Indo-Pak text of the bundled Quran.
 * Letters are aligned by their base form (spelling variants such as ی/ي, ک/ك, ٱ/ا ignored); marks take the rule of the
 * same mark — or of the long-vowel letter it stands for (ٰ ↔ ا, ٖ ↔ ي, ٗ ↔ و) — in the source; a long-vowel letter
 * that only the Indo-Pak text spells out takes the rule of the matching mark there. Used by export-tajweed.mjs.
 */
export const RULES=["ham_wasl","laam_shamsiyah","slnt","madda_normal","madda_permissible","madda_necessary","madda_obligatory","qalaqah","ghunnah","ikhafa","ikhafa_shafawi","iqlab","idgham_ghunnah","idgham_wo_ghunnah","idgham_shafawi","idgham_mutajanisayn","idgham_mutaqaribayn"];
export const isMark=c=>/[\u0610-\u061A\u064B-\u065F\u0670\u06D6-\u06ED\u08D3-\u08FF]/.test(c);
const LET={'ٱ':'ا','أ':'ا','إ':'ا','آ':'ا','ٲ':'ا','ی':'ي','ى':'ي','ۍ':'ي','ې':'ي','ئ':'ي','ٮ':'ي','ک':'ك','ہ':'ه','ۃ':'ة','ھ':'ه','ؤ':'و','ۀ':'ه'};
const base=c=>(isMark(c)||' \u0640\u200C\u200D'.includes(c))?null:(LET[c]||c);
// marks that stand for a long vowel letter
const MARK={'\u0670':'A','\u0672':'A','\u0656':'Y','\u06E6':'Y','\u0649':'Y','\u0657':'W','\u06E5':'W','\u0653':'M'};
function parse(html){const s=html.replace(/<span class=end>[^<]*<\/span>/g,'').trim();const out=[];const st=[];for(let i=0;i<s.length;){if(s[i]==='<'){const e=s.indexOf('>',i);const tag=s.slice(i+1,e);if(tag.startsWith('/'))st.pop();else{const m=/class=([a-z_]+)/.exec(tag);st.push(m?RULES.indexOf(m[1]):-1)}i=e+1}else{out.push({c:s[i],rule:st.length?st[st.length-1]:-1});i++}}return out}
function lcs(a,b){const n=a.length,m=b.length,W=m+1,dp=new Uint16Array((n+1)*W);for(let i=n-1;i>=0;i--)for(let j=m-1;j>=0;j--)dp[i*W+j]=a[i]===b[j]?dp[(i+1)*W+j+1]+1:Math.max(dp[(i+1)*W+j],dp[i*W+j+1]);const mt=new Int32Array(n).fill(-1);let i=0,j=0;while(i<n&&j<m){if(a[i]===b[j]){mt[i]=j;i++;j++}else if(dp[(i+1)*W+j]>=dp[i*W+j+1])i++;else j++}return mt}
const kind=c=>MARK[c]||({'ا':'A','ٲ':'A','ي':'Y','ى':'Y','ی':'Y','و':'W'})[c]||c;
/** rule per UTF-16 char of the Indo-Pak text */
export function indoPakRules(ip, html){
  const src=parse(html);const chars=ip.split('');
  const A=[],Ai=[];chars.forEach((c,i)=>{const b=base(c);if(b){A.push(b);Ai.push(i)}});
  const B=[],Bi=[];src.forEach((x,i)=>{const b=base(x.c);if(b){B.push(b);Bi.push(i)}});
  const mt=lcs(A,B);const rule=new Array(chars.length).fill(-1);const origin=new Array(chars.length).fill(-1);
  const srcOf=new Map();mt.forEach((j,k)=>{if(j>=0){srcOf.set(Ai[k],Bi[j]);origin[Ai[k]]=Bi[j];rule[Ai[k]]=src[Bi[j]].rule}});
  // marks: find the same kind of mark (or the long-vowel letter it stands for) in the source cluster
  for(let k=0;k<Ai.length;k++){const li=Ai[k];const j=srcOf.get(li);if(j==null)continue;
    const endI=k+1<Ai.length?Ai[k+1]:chars.length;
    // source cluster: j .. next matched source letter
    let jn=src.length;for(let kk=k+1;kk<Ai.length;kk++){const s2=srcOf.get(Ai[kk]);if(s2!=null){jn=s2;break}}
    const cl=[];for(let t=j+1;t<jn;t++)cl.push(src[t]);
    let jn2=src.length;{let seen=0;for(let kk=k+1;kk<Ai.length;kk++){const s2=srcOf.get(Ai[kk]);if(s2!=null){if(++seen===2){jn2=s2;break}}}}
    const cl2=[];for(let t=jn+1;t<jn2&&t<src.length;t++)cl2.push(src[t]);
    for(let i=li+1;i<endI;i++){const c=chars[i];if(c===' ')continue;
      const want=MARK[c]||c;
      const hitm=cl.find(x=>(MARK[x.c]||x.c)===want||(want==='A'&&x.c==='ا')||(want==='Y'&&(x.c==='ي'||x.c==='ى'))||(want==='W'&&x.c==='و')||(c==='\u0652'&&x.c==='\u06DF')||(c==='\u06E1'&&(x.c==='\u0652'||x.c==='\u06DF')));
      const hit2=hitm||(MARK[c]?cl2.find(x=>kind(x.c)===MARK[c]&&x.rule>=0):null);
      if(hit2&&hit2.rule>=0){rule[i]=hit2.rule;origin[i]=src.indexOf(hit2)}else if(rule[li]>=0&&!MARK[c])rule[i]=rule[li];
    }}
  for(let k=0;k<Ai.length;k++){if(mt[k]>=0)continue;const li=Ai[k];const kd=kind(chars[li]);if(!'AYW'.includes(kd)||kd.length!==1)continue;
    let p=k-1;while(p>=0&&mt[p]<0)p--;let q=k+1;while(q<Ai.length&&mt[q]<0)q++;
    const from=p>=0?Bi[mt[p]]+1:0,to=q<Ai.length?Bi[mt[q]]:src.length;
    for(let t2=from;t2<to;t2++){const x=src[t2];if(x.rule>=0&&(kind(x.c)===kd||(kd==='A'&&x.c==='ٰ'))){rule[li]=x.rule;origin[li]=t2;
      for(let i=li+1;i<chars.length&&isMark(chars[i]);i++)if(rule[i]<0)rule[i]=x.rule;break}}}
  return {rule,src,origin};
}

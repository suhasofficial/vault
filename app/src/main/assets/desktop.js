'use strict'
const $ = id => document.getElementById(id)
const text = (id,value) => { $(id).textContent = value }
function node(tag,cls,content) {
  const el = document.createElement(tag)
  if (cls) el.className = cls
  if (content != null) el.textContent = content
  return el
}
function vector(tag,attrs={}) {
  const el = document.createElementNS('http://www.w3.org/2000/svg',tag)
  for (const [key,value] of Object.entries(attrs)) el.setAttribute(key,value)
  return el
}
const paths = {
  bank:'M3 9h18L12 3zM5 12v6m5-6v6m4-6v6m5-6v6M3 21h18',
  cash:'M3 6h18v12H3zM8 12h.1m7.9 0h.1M12 9a3 3 0 1 0 .01 0',
  card:'M2 5h20v14H2zM2 10h20m-16 5h3',
  transfer:'M3 8h17l-4-4m5 12H4l4 4',
  expense:'M5 19 19 5M8 5h11v11',
  income:'M19 5 5 19M5 8v11h11',
  food:'M4 3v6q4 4 8 0V3M8 3v18m11 0V3q-5 4-4 11h4',
  shopping:'M4 7h16l1 14H3zM8 9V6a4 4 0 0 1 8 0v3',
  travel:'M4 15l2-9h12l2 9v4H4zM5 12h14M7 15h1m8 0h1M6 19v2m12-2v2',
  bills:'M6 3h12v18l-3-2-3 2-3-2-3 2zM9 8h6m-6 5h5'
}
function icon(name,color) {
  const box=node('span','icon'),svg=vector('svg',{viewBox:'0 0 24 24','aria-hidden':'true'})
  box.style.setProperty('--hue', color)
  svg.append(vector('path',{d:paths[name] || paths.expense}))
  box.append(svg)
  return box
}
let session, token, timer, revision='', ended=false
let data, locale, number, decimal, selected, kind='', limit=40
const meta=document.querySelector('meta[name="vault-session"]')
const send = async (path, body='', headers={}) => {
  const ctrl=new AbortController(), timeout=setTimeout(()=>ctrl.abort(),8000)
  try {
    const response=await fetch(path,{method:'POST',cache:'no-store',credentials:'omit',redirect:'error',
      headers,body,signal:ctrl.signal})
    const bytes=new Uint8Array(await response.arrayBuffer())
    return {status:response.status,bytes,revision:response.headers.get('X-Vault-Revision')}
  } finally { clearTimeout(timeout) }
}
function stop(reason) {
  if (ended) return
  ended=true
  clearTimeout(timer)
  if (token) fetch('/stop',{method:'POST',keepalive:true,headers:{'X-Vault-Session':token},
    credentials:'omit',redirect:'error'}).catch(()=>{})
  if (session) session.clear()
  if ($('entry').open) $('entry').close()
  session=token=data=editor=null
  $('dashboard').remove()
  $('gate').hidden=false
  for (const name of ['login','confirm','safety','stop']) $(name).hidden=true
  text('last',''); text('confirm',''); text('prompt','Session ended')
  text('hint',reason); text('state','Disconnected')
  $('state').className='badge'
}
const endedHint='Start sharing again on your phone and open the new address to reconnect.'
$('stop').onclick=()=>stop(endedHint)
window.addEventListener('pagehide',()=>stop(endedHint))
// A background tab can have its timer suspended. Confirm access before showing it again.
document.addEventListener('visibilitychange',()=>{
  if (!ended && revision && document.hidden) {
    if ($('entry').open) $('entry').style.visibility='hidden'
    $('dashboard').hidden=true
    text('state','Checking connection')
    $('state').classList.remove('live')
  }
})
async function poll() {
  if (ended) return
  try {
    const r=await send('/data','',{'X-Vault-Session':token,'X-Vault-Revision':revision || '0'})
    if (ended) return
    if (r.status===200) {
      const report=session.open(r.bytes)
      receive(report)
      revision=r.revision
      $('gate').hidden=true
    } else if (r.status!==202 && r.status!==204) return stop(endedHint)
    if (revision && !document.hidden) {
      $('dashboard').hidden=false
      $('entry').style.visibility=''
      text('state','Connected'); $('state').classList.add('live')
    }
    if (revision) text('last','Last contact '+new Date().toLocaleTimeString())
    timer=setTimeout(poll,revision ? 2300 : 1000)
  } catch (_) { stop('Connection lost. '+endedHint) }
}
$('login').onsubmit=async event=>{
  event.preventDefault()
  if (ended || $('connect').disabled) return
  $('connect').disabled=true
  text('error','')
  try {
    session=VaultPairing.pair(meta.content,$('pin').value)
    $('pin').value=''
    const r=await send('/pair',session.body)
    if (ended) return
    if (r.status===403) {
      session.clear(); session=null
      text('error','Incorrect PIN or browser already paired. Check your phone.')
      $('connect').disabled=false; $('pin').focus()
      return
    }
    if (r.status!==200) return stop(endedHint)
    token=new TextDecoder().decode(r.bytes)
    $('login').hidden=true
    text('state','Waiting for approval')
    text('prompt','Check your phone')
    text('hint','Approve this browser in Vault only if both screens show this code.')
    text('confirm',session.code)
    $('confirm').hidden=$('stop').hidden=false
    await poll()
  } catch (_) { stop('Could not connect. '+endedHint) }
}
function money(v,sign=false) {
  const prefix=v<0n?'−':sign && v>0n?'+':''
  const abs=v<0n?-v:v
  return prefix+data.symbol+number.format(abs/100n)+decimal+String(abs%100n).padStart(2,'0')
}
const pad=n=>String(n).padStart(2,'0')
function monthAt(ym,delta) {
  const [y,m]=ym.split('-').map(Number), d=new Date(Date.UTC(y,m-1+delta,1))
  return d.toISOString().slice(0,7)
}
const lastDay=ym=>new Date(Date.UTC(+ym.slice(0,4),+ym.slice(5),0)).getUTCDate()
const dayText=(iso,options)=>new Date(iso+'T12:00:00Z').toLocaleDateString(locale,{...options,timeZone:'UTC'})
function options(id,first,values) {
  const el=$(id), old=el.value
  el.replaceChildren(new Option(first,''))
  for (const [value,title] of values) el.add(new Option(title,value))
  if (values.some(([v])=>v===old)) el.value=old
}
function receive(report) {
  const chosen=$('account').value
  const prior=chosen && data?.accounts[Number(chosen)]
  data=report
  locale=data.locale || undefined
  number=new Intl.NumberFormat(locale,{maximumFractionDigits:0})
  decimal=new Intl.NumberFormat(locale).formatToParts(1.1).find(p=>p.type==='decimal')?.value || '.'
  if (!selected) selected=data.today.slice(0,7)
  for (const a of data.accounts) a.amount=BigInt(a.amount)
  for (const r of data.rows) {
    r.amount=BigInt(r.amount); r.spent=BigInt(r.spent); r.earned=BigInt(r.earned)
    r.search=[r.name,r.category,data.accounts[r.wallet].name].join(' ').toLowerCase()
  }
  data.rows.sort((a,b)=>b.day.localeCompare(a.day))
  options('account','All accounts',data.accounts.map((a,i)=>[String(i),a.name]))
  if (prior && prior.name!==data.accounts[Number(chosen)]?.name) $('account').value=''
  options('category','All categories',[...new Set(data.rows.map(r=>r.category))].sort().map(x=>[x,x]))
  const cards=$('accounts')
  cards.replaceChildren()
  text('scope',data.accounts.length+' active')
  if (!data.accounts.length) cards.append(node('p','meta','No active accounts'))
  data.accounts.forEach((a,i)=>{
    const btn=node('button','wallet'), info=node('div')
    info.append(node('span','meta',a.name),node('span','money',money(a.amount)))
    btn.append(icon(a.kind,a.color),info)
    btn.onclick=()=>{ $('account').value=$('account').value===String(i)?'':String(i); refresh() }
    cards.append(btn)
  })
  refresh()
  reconcile()
}
const byAccount=r=>!$('account').value || r.wallet===Number($('account').value)
function refresh() {
  document.querySelectorAll('.wallet').forEach((el,i)=>el.setAttribute('aria-pressed',$('account').value===String(i)))
  limit=40
  transactions()
  insights()
}
function transactions() {
  const query=$('search').value.trim().toLowerCase(), cat=$('category').value, from=$('from').value,to=$('to').value
  const invalid=Boolean(from && to && from>to)
  const rows=invalid?[]:data.rows.filter(r=>byAccount(r) && (!cat || r.category===cat) &&
    (!kind || r.type===kind) && (!query || r.search.includes(query)) &&
    (!from || r.day>=from) && (!to || r.day && r.day<=to))
  text('count',number.format(rows.length))
  $('empty').hidden=invalid || rows.length!==0
  $('invalid').hidden=!invalid
  $('more').hidden=rows.length<=limit
  const container=$('results')
  container.replaceChildren()
  let prev,group
  for (const r of rows.slice(0,limit)) {
    if (prev!==r.day) {
      prev=r.day
      group=node('div','group')
      container.append(node('h3','day',prev?dayText(prev,{weekday:'short',day:'numeric',month:'short',year:'numeric'}):'Unknown date'),group)
    }
    const row=node('div','row'),details=node('div'),catKey=r.category.toLowerCase()
    const type=r.type==='transfer'?'transfer':r.amount>0n?'positive':'negative'
    const label=r.category+' · '+data.accounts[r.wallet].name
    details.append(node('span','name',r.name || r.category),node('span','meta',label))
    row.append(icon(['food','shopping','travel','bills'].includes(catKey)?catKey:r.type,r.color),
      details,node('strong',type,money(r.amount,true)))
    if (r.edit>=0 && data.ticket) {
      const edit=node('button','edit','Edit')
      edit.disabled=Boolean(waiting || sending)
      edit.setAttribute('aria-label','Edit '+r.name)
      edit.onclick=()=>openEditor('edit',r)
      row.append(edit)
    }
    group.append(row)
  }
}
function toggle(value) {
  kind=value
  for (const button of $('types').children) button.setAttribute('aria-pressed',button.dataset.type===kind)
}
for (const b of $('types').children) b.onclick=()=>{ toggle(b.dataset.type); limit=40; transactions() }
for (const id of ['search','category','from','to']) $(id).oninput=()=>{limit=40; transactions()}
$('account').onchange=refresh
$('more').onclick=()=>{limit+=40; transactions()}
$('clear').onclick=()=>{
  for(const id of ['search','category','account','from','to']) $(id).value=''
  toggle(''); refresh()
}
$('prev').onclick=()=>{selected=monthAt(selected,-1);insights()}
$('next').onclick=()=>{selected=monthAt(selected,1);insights()}

function insights() {
  const thisYM=data.today.slice(0,7), before=monthAt(selected,-1)
  const days=selected===thisYM?Number(data.today.slice(-2)):lastDay(selected)
  const priorDays=selected===thisYM?Math.min(days,lastDay(before)):lastDay(before)
  const daily=Array(days+1).fill(0n), previous=Array(priorDays+1).fill(0n)
  const categories=new Map(), annual=Array.from({length:12},()=>({income:0n,expense:0n}))
  let earned=0n
  for (const r of data.rows) {
    if (!byAccount(r) || !r.day || r.day>data.today) continue
    const ym=r.day.slice(0,7), day=Number(r.day.slice(-2))
    if (ym===selected) {
      daily[day]+=r.spent
      earned+=r.earned
      if (r.spent!==0n) {
        const c=categories.get(r.category) || {amount:0n,color:r.color}
        c.amount+=r.spent; categories.set(r.category,c)
      }
    }
    if (ym===before && day<=priorDays) previous[day]+=r.spent
    if (ym.slice(0,4)===selected.slice(0,4)) {
      const slot=annual[Number(ym.slice(5))-1]
      slot.income+=r.earned; slot.expense+=r.spent
    }
  }
  for (const curve of [daily,previous]) for (let i=1;i<curve.length;i++) curve[i]+=curve[i-1]
  const total=daily[days], prior=previous[priorDays], diff=total-prior
  const name=dayText(selected+'-01',{month:'long',year:'numeric'})
  text('period',name)
  $('next').disabled=selected>=thisYM
  $('prev').disabled=selected<='1000-02'
  text('spent',money(total)); text('earned',money(earned)); text('left',money(earned-total))
  $('left').className=earned<total?'negative':''
  text('thisMonth',(thisYM===selected?'So far':'Spent')+' · '+money(total))
  text('priorMonth','Prior · '+money(prior))
  const period=thisYM===selected?'the first '+priorDays+' days of last month':'the previous month'
  text('difference',diff===0n?'Same spending as '+period:
    money(diff<0n?-diff:diff)+(diff>0n?' more than ':' less than ')+period)
  drawLines(daily,previous,lastDay(selected))
  drawCategories(categories)
  drawBars(annual)
  text('basis', $('account').selectedOptions[0].text+' · Monthly charts use personal spending after refunds and splits. Transfers and principal are excluded. Search, category and date filters apply to the list.')
}
function drawLines(current,prior,days) {
  const svg=$('curve')
  svg.replaceChildren()
  const values=current.concat(prior).map(Number)
  const low=Math.min(...values),high=Math.max(...values)
  const y=n=>86-(Number(n)-low)/(high-low || 1)*78
  const x=d=>2+336*d/Math.max(days,prior.length-1)
  const points=curve=>curve.map((v,i)=>x(i)+','+y(v)).join(' ')
  const baseline=vector('line',{x1:2,x2:338,y1:y(0),y2:y(0),stroke:'#182406',opacity:'.18'})
  const area=vector('polygon',{points:points(current)+' '+x(current.length-1)+','+y(0),fill:'#263417',opacity:'.08'})
  svg.append(baseline,area)
  for (const curve of [prior,current]) {
    const line=vector('polyline',{points:points(curve),fill:'none',stroke:curve===prior?'#566a29':'#172007',
      'stroke-width':curve===prior?1.8:2.8,'stroke-linejoin':'round','stroke-linecap':'round'})
    if (curve===prior) line.setAttribute('stroke-dasharray','3 5')
    svg.append(line)
  }
  svg.append(vector('circle',{cx:x(current.length-1),cy:y(current[current.length-1]),r:3.6,fill:'#172007'}))
  svg.setAttribute('aria-label','Cumulative spending. '+$('thisMonth').textContent+'. '+$('priorMonth').textContent)
}
function drawCategories(categories) {
  const entries=[...categories].filter(([,c])=>c.amount!==0n).sort((a,b)=>Number(b[1].amount-a[1].amount))
  const positive=entries.reduce((v,[,c])=>v+(c.amount>0n?c.amount:0n),0n)
  const box=$('categories')
  box.replaceChildren()
  if (!entries.length) box.append(node('p','breakdown','No spending this month.'))
  if (entries.some(([,c])=>c.amount<0n)) box.append(node('p','meta','Shares exclude categories with net refunds.'))
  for (const [name,c] of entries) {
    const percent=c.amount>0n?Number((c.amount*1000n+positive/2n)/positive)/10:0
    const item=node('div','breakdown'), line=node('div','line')
    line.append(node('span','',name),node('span','',money(c.amount)+(c.amount>0n?' · '+percent+'%':' · Net refund')))
    const track=node('div','track'), bar=node('div')
    bar.style.width=percent+'%'; bar.style.backgroundColor=c.color
    track.append(bar); item.append(line,track); box.append(item)
  }
}
function drawBars(year) {
  const box=$('bars')
  box.replaceChildren()
  const values=year.flatMap(m=>[Number(m.income),Number(m.expense)])
  const max=Math.max(0,...values),min=Math.min(0,...values),range=max-min||1
  const zero=-min/range*100
  const labels=year.map((m,i)=>{
    const ym=selected.slice(0,5)+pad(i+1)
    return {ym,month:dayText(ym+'-01',{month:'short'}),amounts:m}
  })
  const detail=({month,amounts})=>month+' · '+money(amounts.income)+' income · '+money(amounts.expense)+' spent'
  const active=labels.find(x=>x.ym===selected)
  const reset=()=>text('barValue',detail(active))
  for(const el of labels) {
    const button=node('button'),bars=node('span','columns')
    button.setAttribute('aria-pressed',el===active)
    button.setAttribute('aria-label',detail(el));button.title=detail(el)
    button.disabled=el.ym>data.today.slice(0,7)
    if (min<0) bars.style.background='linear-gradient(to top, transparent '+zero+'%, var(--sub) '+zero+'%, transparent '+(zero+1)+'%)'
    for(const [i,v] of [el.amounts.income,el.amounts.expense].entries()) {
      const bar=node('i')
      const h=Math.abs(Number(v))/range*100
      bar.style.height=h+'%'
      if (h>0) bar.style.minHeight='2px'
      bar.style.background=i?'var(--red)':'var(--green)'
      bar.style.position='relative'; bar.style.bottom=(v<0n?zero-h:zero)+'%'
      bars.append(bar)
    }
    button.append(bars,node('span','',el.month.slice(0,3)))
    button.onmouseenter=button.onfocus=()=>text('barValue',detail(el))
    button.onmouseleave=button.onblur=reset
    button.onclick=()=>{selected=el.ym;insights()}
    box.append(button)
  }
  reset()
}

// The browser can propose a change. Only the authenticated phone UI can accept it.
let editor=null, waiting='', sending=false
function status(message,tone='') {
  text('status',message)
  $('status').dataset.tone=tone
}
function tasks() {
  const blocked=Boolean(waiting || sending || !data.ticket || !data.accounts.length)
  $('newEntry').disabled=blocked
  $('payBill').disabled=blocked || !data.bills?.length
  $('useTemplate').disabled=blocked || !data.templates?.length
  for (const el of document.querySelectorAll('.edit')) el.disabled=blocked
}
function reconcile() {
  if (waiting && data.outcome?.startsWith(waiting+':')) {
    const result=data.outcome.split(':')[1]
    waiting=''
    if (result==='saved') status('Saved in Vault.','ok')
    else if (result==='rejected') status('Declined on your phone. Nothing was saved.')
    else status('Vault could not save this request. Check the latest details and try again.','error')
  }
  if (editor && editor.ticket!==data.ticket && !sending) {
    $('entry').close()
    status('Vault changed while you were editing. Reopen the form to use the latest details.')
  }
  tasks()
}
function selectOptions(id,title,pairs,index) {
  options(id,title,pairs)
  $(id).value=index!=null && index>=0 ? String(index) : ''
}
function setType(category) {
  const type=$('direction').value
  const bill=editor.action==='bill'
  const transfer=!bill && type==='transfer'
  $('choiceLabel').hidden=transfer || bill
  $('choice').disabled=transfer || bill
  $('destinationLabel').hidden=!transfer
  $('destination').required=transfer
  $('destination').disabled=!transfer
  text('walletTitle',transfer?'From account':'Account')
  const cats=data.choices.flatMap((c,i)=>c.type===type?[[String(i),c.name]]:[])
  selectOptions('choice',cats.length?'Choose a category':'Add a category on your phone first',cats,category)
  for (const o of $('destination').options) o.disabled=Boolean(o.value && o.value===$('wallet').value)
  if ($('destination').value===$('wallet').value) $('destination').value=''
}
function fill(item) {
  const bill=editor.action==='bill'
  const type=item?.type || 'expense'
  $('entryFields').hidden=!item && editor.action==='template' || bill
  $('billInfo').hidden=!bill || !item
  $('direction').disabled=editor.action!=='new'
  for (const id of ['merchant','value','when']) $(id).disabled=bill
  $('direction').value=type
  $('merchant').value=item?.name || ''
  $('when').value=item?.day || data.today
  $('when').max=data.today
  text('valueTitle','Amount ('+data.symbol+')')
  const cents=BigInt(item?.amount || 0)
  const amount=cents<0n?-cents:cents
  $('value').value=amount?String(amount/100n)+'.'+pad(amount%100n):''
  if (bill && item) text('billInfo',money(amount)+' · '+item.category+'\nDue '+dayText(item.due,{dateStyle:'medium'}))
  const choices=data.accounts.map((a,i)=>[String(i),a.name+' · '+money(a.amount)])
  const initial=item?.wallet ?? ($('account').value || (choices.length===1?0:-1))
  selectOptions('wallet','Choose an account',choices,initial)
  selectOptions('destination','Choose another account',choices,item?.destination)
  const cat=editor.action==='edit'?data.choices.findIndex(c=>c.name===item.category && c.type===type):item?.category
  setType(cat)
  $('submit').disabled=$('source').required && !item
  text('issue','')
}
function openEditor(action,row) {
  if (waiting || sending || ended || !data.ticket) return
  editor={action,ticket:data.ticket,ref:row?.edit}
  text('entryTitle',{'new':'Add transaction',edit:'Edit transaction',template:'Use a template',bill:'Record bill payment'}[action])
  const list=action==='template'?data.templates:action==='bill'?data.bills:null
  $('sourceLabel').hidden=!list
  $('source').required=!!list
  $('source').disabled=!list
  if (list) {
    text('sourceTitle',action==='bill'?'Unpaid bill':'Saved template')
    selectOptions('source','Choose one',list.map((item,i)=>[String(i),item.name+(item.amount?' · '+money(BigInt(item.amount)):'')]))
    $('source').onchange=()=>{
      editor.ref=$('source').value===''?undefined:Number($('source').value)
      fill(list[editor.ref])
    }
  }
  fill(row)
  $('entry').showModal()
}
$('newEntry').onclick=()=>openEditor('new')
$('useTemplate').onclick=()=>openEditor('template')
$('payBill').onclick=()=>openEditor('bill')
$('wallet').onchange=()=>setType($('choice').value || null)
$('direction').onchange=()=>setType()
$('cancel').onclick=()=>$('entry').close()
$('entry').onclose=()=>{ editor=null; $('draft').reset() }
$('draft').onsubmit=async event=>{
  event.preventDefault()
  if (!editor || sending || waiting || ended || editor.ticket!==data.ticket) return
  const request={...editor,wallet:Number($('wallet').value)}
  if (request.action!=='bill') {
    const name=$('merchant').value.trim()
    const amount=$('value').value.trim().replace(',','.')
    if (!name || /[\p{Cc}\p{Cf}]/u.test(name)) return text('issue','Enter a name without control characters.')
    if (!/^[0-9]{1,12}([.][0-9]{1,2})?$/.test(amount) || !/[1-9]/.test(amount))
      return text('issue','Enter a positive amount with up to two decimal places.')
    Object.assign(request,{name,amount,type:$('direction').value,day:$('when').value,
      category:Number($('choice').value),destination:Number($('destination').value)})
  }
  sending=true
  $('submit').disabled=true
  try {
    const response=await send('/draft',session.draft(request),{'X-Vault-Session':token})
    if (ended) return
    $('entry').close()
    if (response.status===202) {
      waiting=request.ticket
      status('Waiting for your review. Open the Vault Desktop notification on your phone.')
    } else status('Request declined. Check the latest details in Vault and try again.','error')
  } catch (_) {
    if (!ended) {
      $('entry').close()
      status('Connection interrupted. Check your phone before sending again.','error')
    }
  } finally {
    sending=false
    if (!ended) reconcile()
  }
}

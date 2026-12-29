
const $=id=>document.getElementById(id);
let internal="",external="",result=null,busy=false,rev=0,fileRev={internal:0,external:0};
function message(t,error=false){$("message").textContent=t;$("message").classList.toggle("error",error)}
function buttons(){$("run").disabled=busy||!internal||!external;$("sample").disabled=busy;$("download").disabled=busy||!result||!result.summary.exceptions}
function clear(){$("auditLog").hidden=true;result=null;for(const id of ["total","matched","exceptions","rate"])$(id).textContent="—";$("bar").style.width="0";$("legend").textContent="";draw();buttons()}
async function api(path,body){const r=await fetch(path,body?{method:"POST",headers:{"Content-Type":"application/json"},body:JSON.stringify(body)}:{});const j=await r.json();if(!r.ok)throw Error(typeof j.detail==="string"?j.detail:"Request invalid.");return j}
async function read(which,e){rev++;const n=++fileRev[which];const file=e.target.files[0];if(which==="internal")internal="";else external="";clear();if(!file)return;if(file.size>250000){message("Maximum file size is 250 KB.",true);return}try{const t=await file.text();if(n!==fileRev[which])return;if(which==="internal"){internal=t;$("iname").textContent=file.name}else{external=t;$("ename").textContent=file.name}message("File loaded. Select both files, then Run reconciliation.")}catch(err){message(err.message,true)}buttons()}
$("internal").addEventListener("change",e=>read("internal",e));$("external").addEventListener("change",e=>read("external",e));
$("sample").onclick=async()=>{if(busy)return;const n=++rev;fileRev.internal++;fileRev.external++;busy=true;buttons();try{const d=await api("/api/sample");if(n!==rev)return;internal=d.internal_csv;external=d.external_csv;$("internal").value="";$("external").value="";$("iname").textContent="internal_sample.csv (7 synthetic rows)";$("ename").textContent="external_sample.csv (6 synthetic rows)";clear();message("Sample data loaded. Click Run reconciliation.")}catch(e){message(e.message,true)}finally{busy=false;buttons()}};
$("run").onclick=async()=>{if(busy)return;busy=true;const n=rev;clear();buttons();try{const d=await api("/api/reconcile",{internal_csv:internal,external_csv:external});if(n!==rev)return;result=d;refreshHistory();const s=d.summary;for(const k of ["total","matched","exceptions"])$(k).textContent=s[k];$("rate").textContent=s.match_rate+"%";$("bar").style.width=s.match_rate+"%";$("legend").textContent="Mismatches: "+s.mismatches+" · Missing internal: "+s.missing_internal+" · Missing external: "+s.missing_external+" · Duplicates: "+s.duplicates;draw();message("Reconciled "+s.internal_rows+" internal rows against "+s.external_rows+" external rows.")}catch(e){message(e.message,true)}finally{busy=false;buttons()}};
function draw(){
$("batchInfo").textContent=result?"Batch: "+result.batch_id:"No active batch.";
const tbody=$("rows");tbody.replaceChildren();const f=$("filter").value,q=$("search").value.toLowerCase();const rows=result?result.results.filter(r=>(f==="ALL"||f==="EXCEPTIONS"&&r.status!=="MATCHED"||f===r.status)&&r.trade_id.toLowerCase().includes(q)):[];for(const r of rows){const tr=document.createElement("tr");const vals=[r.trade_id,r.status,r.internal?.amount??(r.internal_count>1?"Multiple":"—"),r.external?.amount??(r.external_count>1?"Multiple":"—"),r.detail];vals.forEach((v,i)=>{const td=document.createElement("td");if(i===1){const b=document.createElement("span");b.className="badge "+(v==="MATCHED"?"matched":v==="DUPLICATE"?"duplicate":"");b.textContent=v.replaceAll("_"," ");td.append(b)}else td.textContent=v;if(i===4)td.className="detail";tr.append(td)});
const c=document.createElement("td");
const label=document.createElement("div");
label.textContent=r.case_state||"N/A";
c.append(label);
if(r.case_state==="OPEN"){
const b=document.createElement("button");
b.className="secondary case-button";
b.textContent="Resolve";
b.onclick=()=>resolveCase(r.trade_id);
c.append(b);
}
if(r.resolution_note){
const note=document.createElement("small");
note.textContent=r.resolution_note;
c.append(note);
}
tr.append(c);
tbody.append(tr)
}$("empty").hidden=rows.length>0;$("empty").textContent=result?"No trades match this filter.":"No results yet."}
$("filter").onchange=draw;$("search").oninput=draw;
function safeCSV(x){let s=String(x??"");if(/^[=+\-@\t\r]/.test(s))s="'"+s;return '"'+s.replaceAll('"','""')+'"'}
$("download").onclick=()=>{if(!result)return;const lines=[["trade_id","status","internal_amount","external_amount","detail"],...result.results.filter(r=>r.status!=="MATCHED").map(r=>[r.trade_id,r.status,r.internal?.amount,r.external?.amount,r.detail])];const blob=new Blob([lines.map(r=>r.map(safeCSV).join(",")).join("\r\n")],{type:"text/csv;charset=utf-8"});const url=URL.createObjectURL(blob);const a=document.createElement("a");a.href=url;a.download="trade_exceptions.csv";a.click();setTimeout(()=>URL.revokeObjectURL(url),1000)};
buttons();

async function refreshHistory(){
try{
const list=await api("/api/batches");
$("history").replaceChildren();
for(const row of list){
const option=document.createElement("option");
option.value=row.batch_id;
option.textContent=new Date(row.created_ms).toLocaleString()+" · "+row.batch_id.slice(0,8);
$("history").append(option);
}
}catch(e){message(e.message,true)}
}

function renderSaved(data){
result=data;
const s=data.summary;
for(const k of ["total","matched","exceptions"])$(k).textContent=s[k];
$("rate").textContent=s.match_rate+"%";
$("bar").style.width=s.match_rate+"%";
$("legend").textContent="Mismatches: "+s.mismatches+" · Missing internal: "+s.missing_internal+" · Missing external: "+s.missing_external+" · Duplicates: "+s.duplicates;
$("auditLog").hidden=true;
draw();
buttons();
}

$("loadBatch").onclick=async()=>{
if(busy||!$("history").value)return;
const n=++rev;
busy=true;
buttons();
try{
const d=await api("/api/batches/"+$("history").value);
if(n===rev){renderSaved(d);message("Saved batch loaded.")}
}catch(e){message(e.message,true)}
finally{busy=false;buttons()}
};

async function resolveCase(trade){
if(busy||!result)return;
const id=result.batch_id;
const note=window.prompt("Resolution note (synthetic review only):");
if(!note||!note.trim())return;
busy=true;
buttons();
try{
const d=await api("/api/batches/"+id+"/cases/"+encodeURIComponent(trade)+"/resolve",{note});
if(result?.batch_id===id){renderSaved(d);message("Exception marked resolved. Original reconciliation result retained.")}
}catch(e){message(e.message,true)}
finally{busy=false;buttons()}
}

$("audit").onclick=async()=>{
if(!result||busy)return;
const id=result.batch_id;
try{
const rows=await api("/api/batches/"+id+"/audit");
if(result?.batch_id!==id)return;
$("auditLog").textContent=rows.map(r=>new Date(r.created_ms).toLocaleString()+" | "+r.trade_id+" | "+r.action+" | "+r.note).join("\n")||"No exception events.";
$("auditLog").hidden=false;
}catch(e){message(e.message,true)}
};

refreshHistory();

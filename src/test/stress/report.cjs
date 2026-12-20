// node src/test/stress/report.cjs build/stress-run/ticks.csv
const fs=require("node:fs");
const records=fs.readFileSync(process.argv[2],"utf8").trim().split(/\r?\n/).slice(1).map(line=>{
	const [i,phase,work,gap,load,mem]=line.split(",");
	return {i:+i,phase,work:work/1e6,gap:gap/1e6,load:load/1e6,mem:+mem};
});
if(records.length!==2400 || records.some((r,i)=>r.i!==i+1 || r.work<=0 || r.gap<=0)) throw new Error("Incomplete tick log");
const sum=a=>a.reduce((a,b)=>a+b,0);
const f=x=>x.toFixed(2);
console.log("| Фаза | Тики | TPS | Среднее мс | p95 | p99 | Макс. | >50 мс | Интервал макс. мс | Мин. TPS за 5 с* |");
console.log("|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|");
for(const phase of new Set(records.map(r=>r.phase))) {
	const rows=records.filter(r=>r.phase===phase);
	const a=rows.map(r=>r.work).sort((a,b)=>a-b),g=rows.map(r=>r.gap);
	const percentile=p=>a[Math.ceil(p*a.length)-1];
	const worst=Math.max(...g.slice(99).map((_,i)=>sum(g.slice(i,i+100))));
	console.log("| "+[phase,a.length,f(a.length*1000/sum(g)),f(sum(a)/a.length),f(percentile(.95)),f(percentile(.99)),f(a.at(-1)),a.filter(x=>x>50).length,f(Math.max(...g)),f(100000/worst)].join(" | ")+" |");
}
console.log("\n\* Минимальная скорость на скользящем окне в 100 тиков. При задержках окно длится дольше 5 секунд.");
console.log("\n| Тик | Фаза | Работа, мс | Интервал, мс | Внутри генератора нагрузки, мс |\n|---:|---|---:|---:|---:|");
for(const r of records.filter(r=>r.phase!=="warmup").sort((a,b)=>b.work-a.work).slice(0,12))
	console.log("| "+[r.i,r.phase,f(r.work),f(r.gap),f(r.load)].join(" | ")+" |");

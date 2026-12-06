const salah=require(process.argv[2]+'/www/salah.js'), q=require(process.argv[2]+'/www/qibla-core.js');
const pts=[['srinagar',34.0837,74.7973,5.5],['makkah',21.4225,39.8262,3],['london',51.5074,-0.1278,0],['newyork',40.7128,-74.006,-5],['sydney',-33.8688,151.2093,11],['tromso',69.6492,18.9553,1],['reykjavik',64.1466,-21.9426,0],['singapore',1.3521,103.8198,8],['jakarta',-6.2,106.8,7]];
const dates=[[2026,1,15],[2026,3,20],[2026,6,21],[2026,9,23],[2026,12,21],[2027,2,28],[2028,2,29]];
const meths=Object.keys(salah.METHODS);
const out=[];
for(const [n,lat,lng,tz] of pts)for(const [y,m,d] of dates)for(const me of meths)for(const asr of ['standard','hanafi']){
  const h=salah.computeHours(y,m,d,lat,lng,tz,me,asr);
  out.push(['P',y,m,d,lat,lng,tz,me,asr,...['fajr','sunrise','dhuhr','asr','maghrib','isha'].map(k=>String(h[k]))].join(' '));
}
for(const [n,lat,lng] of pts.concat([['np',89.9,0],['sp',-89.9,10],['kaaba',21.422487,39.826206],['dl',0,179.9]])){
  out.push(['Q',lat,lng,String(q.bearing(lat,lng)),String(q.distanceKm(lat,lng))].join(' '));
}
console.log(out.join('\n'));

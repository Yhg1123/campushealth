// 【后端测试】【活动海报】验证图片、海报配置与展示状态的接口行为。
import assert from 'node:assert/strict'
import {readFile} from 'node:fs/promises'
import {join} from 'node:path'
import {root} from './build.mjs'

export async function testPosters({admin,student,other,port,mark}){
 const request=async(client,file,expected=200,csrf=true)=>{const body=new FormData();body.append('file',new Blob([file]),'poster.jpg');const response=await fetch(`http://127.0.0.1:${port}/api/poster-images`,{method:'POST',headers:{Cookie:client.cookie,...(csrf?{'X-CSRF-Token':client.csrf}:{})},body});assert.equal(response.status,expected);return response.json()}
 const image=await readFile(join(root,'frontend/public/images/campus-running.jpg'))
 await request(student,image,403);await request(admin,image,403,false);await request(admin,'<svg onload="alert(1)"></svg>',400);await request(admin,Buffer.alloc(4*1024*1024+1),400)
 const uploaded=await request(admin,image);assert.ok(uploaded.width>64&&uploaded.width<=2400);assert.match(uploaded.url,/^\/api\/poster-images\/PI[0-9a-f]{24}$/)
 const photo=await fetch(`http://127.0.0.1:${port}${uploaded.url}`,{headers:{Cookie:student.cookie}});assert.equal(photo.status,200);assert.equal(photo.headers.get('content-type'),'image/jpeg');assert.ok((await photo.arrayBuffer()).byteLength>1000)
 const anonymous=await fetch(`http://127.0.0.1:${port}${uploaded.url}`);assert.equal(anonymous.status,401)
 mark('海报图片上传的管理员权限、CSRF、大小与文件内容校验，以及登录后图片读取')
 const ws=await admin.get(),today=ws.serverDate,day=delta=>{const d=new Date(today+'T12:00:00Z');d.setUTCDate(d.getUTCDate()+delta);return d.toISOString().slice(0,10)}
 const loginUrl='http://127.0.0.1:'+port+'/api/login-banners'
 const publicList=async expectedCache=>{
   const response=await fetch(loginUrl)
   assert.equal(response.status,200)
   if(expectedCache && process.env.CAMPUS_REDIS_PORT)assert.equal(response.headers.get('x-banner-cache'),expectedCache)
   assert.match(response.headers.get('cache-control'),/no-store/)
   return (await response.json()).banners
 }
 const readImage=async status=>{
   const response=await fetch(loginUrl+'/images/'+uploaded.id)
   assert.equal(response.status,status)
   if(status===200){
     assert.equal(response.headers.get('content-type'),'image/jpeg')
     assert.match(response.headers.get('cache-control'),/no-store/)
   }
   await response.arrayBuffer()
 }
 const initial=await publicList()
 if(process.env.CAMPUS_REDIS_PORT)assert.deepEqual(await publicList('HIT'),initial)
 assert.deepEqual(initial.map(b=>b.theme),['running','teal','blue'])
 assert.equal((await student.get()).loginBanners,undefined)
 const login={title:'校园服务',secondLine:'开放预约',label:'新学期',subtitle:'服务时间已更新',theme:'running',sort:2,enabled:true,imageId:uploaded.id,startsOn:day(1),endsOn:day(2)}
 const loginAdmin='/admin/login-banners'
 await student.post(loginAdmin,login,403)
 await admin.post(loginAdmin,{...login,endsOn:today},400)
 await admin.post(loginAdmin,{...login,imageId:'missing'},400)
 await admin.post(loginAdmin,{...login,title:' '},400)
 const loginId=(await admin.post(loginAdmin,login)).id
 const loginPath=loginAdmin+'/'+loginId
 const current=async()=>(await admin.get()).loginBanners.find(b=>b.id===loginId)
 const future=await current()
 assert.equal(future.displayStatus,'未开始')
 assert.deepEqual(await publicList(),initial)
 await readImage(404)
 await admin.put(loginPath,{...future,startsOn:day(-2),endsOn:day(-1)})
 assert.equal((await current()).displayStatus,'已结束')
 assert.deepEqual(await publicList(),initial)
 await readImage(404)
 await admin.put(loginPath,{...await current(),startsOn:today,endsOn:today})
 await admin.put(loginPath,future,409)
 await admin.post(loginPath+'/status',{enabled:false,version:future.version},409)
 const visible=await publicList('MISS')
 if(process.env.CAMPUS_REDIS_PORT)assert.deepEqual(await publicList('HIT'),visible)
 assert.equal(visible.length,4)
 assert.equal(visible[0].id,initial[0].id)
 assert.equal(visible.at(-1).id,initial[2].id)
 assert.deepEqual(visible.find(b=>b.id===loginId),{id:loginId,title:login.title,secondLine:login.secondLine,label:login.label,subtitle:login.subtitle,theme:login.theme,imageUrl:'/api/login-banners/images/'+uploaded.id})
 assert.deepEqual((await admin.get()).banners,ws.banners)
 await readImage(200)
 await admin.post(loginPath+'/status',{enabled:false,version:(await current()).version})
 assert.deepEqual(await publicList('MISS'),initial)
 if(process.env.CAMPUS_REDIS_PORT)assert.deepEqual(await publicList('HIT'),initial)
 await readImage(404)
 mark('登录海报的匿名只读范围、日期边界、排序、图片撤回、版本校验与首页隔离')
 const base={title:'活动公告测试',subtitle:'活动提醒',theme:'teal',sort:1,enabled:true,kind:'notice',imageId:uploaded.id,presentation:'poster',content:'报到流程\n携带学生证',startsOn:today,endsOn:day(2)}
 const id=(await admin.post('/admin/banners',base)).id
 let poster=(await student.get()).banners.find(b=>b.id===id);assert.ok(poster);assert.equal(poster.imageUrl,uploaded.url);assert.equal(poster.content,base.content)
 await readImage(404)
 await student.post('/admin/banners',base,403);await admin.post('/admin/banners',{...base,endsOn:day(-1)},400);await admin.post('/admin/banners',{...base,imageId:'PIbad'},400)
 const change=async(values)=>{const latest=(await admin.get()).banners.find(b=>b.id===id);await admin.put('/admin/banners/'+id,{...latest,...values});return latest}
 const old=await change({startsOn:day(1)});assert.equal((await student.get()).banners.some(b=>b.id===id),false);await admin.put('/admin/banners/'+id,{...old,title:'并发编辑'},409)
 await change({startsOn:day(-3),endsOn:day(-1)});assert.equal((await student.get()).banners.some(b=>b.id===id),false)
 await change({startsOn:today,endsOn:day(2)});const latest=(await admin.get()).banners.find(b=>b.id===id);await admin.post('/admin/banners/'+id+'/status',{enabled:false,version:latest.version});assert.equal((await student.get()).banners.some(b=>b.id===id),false)
 mark('活动海报保存、展示期限自动生效、停用同步与并发修改保护')
 const slot=ws.schedules.find(s=>s.date>today&&s.status==='开放'&&ws.hospitals.find(h=>h.id===s.hospitalId)?.kind==='campus')
 // 【后端测试】【活动与海报】体检活动关联开放排班，问卷活动根据学生提交状态决定展示。
 const booking=(await admin.post('/admin/banners',{...base,title:'专项体检活动',presentation:'cover',kind:'booking',scheduleId:slot.id})).id
 poster=(await student.get()).banners.find(b=>b.id===booking);assert.ok(poster);assert.equal(poster.scheduleId,slot.id);assert.equal(poster.hospitalId,slot.hospitalId);assert.equal(poster.typeId,slot.typeId)
 await admin.post('/admin/banners',{...base,kind:'booking',scheduleId:slot.id,hospitalId:'invalid'},400)
 const reviewer=ws.users.find(u=>u.role==='医生'&&u.enabled)
 const survey=(await admin.post('/surveys',{title:'海报问卷联动',description:'隔离测试',start:today,end:day(3),reviewerId:reviewer.id,assessmentEnabled:false,questions:[{id:'q1',title:'是否了解报到地点',type:'单选',required:true,options:['了解','需要帮助']}]})).id
 await admin.post('/admin/banners',{...base,kind:'survey',surveyId:survey},400)
 await admin.post('/surveys/'+survey+'/publish')
 const surveyPoster=(await admin.post('/admin/banners',{...base,kind:'survey',surveyId:survey,hideCompleted:true})).id
 assert.ok((await student.get()).banners.some(b=>b.id===surveyPoster))
 const submission=await student.post('/surveys/'+survey+'/submissions',{version:1,answers:{q1:'了解'}})
 assert.equal((await student.get()).banners.some(b=>b.id===surveyPoster),false);assert.ok((await other.get()).banners.some(b=>b.id===surveyPoster))
 const surveyRow=(await admin.get()).banners.find(b=>b.id===surveyPoster);await admin.put('/admin/banners/'+surveyPoster,{...surveyRow,hideCompleted:false})
 poster=(await student.get()).banners.find(b=>b.id===surveyPoster);assert.equal(poster.actionText,'查看我的回答');assert.equal(poster.submissionId,submission.id)
 await admin.post('/surveys/'+survey+'/close');assert.equal((await student.get()).banners.some(b=>b.id===surveyPoster),false)
 mark('海报与准确体检排班、已发布问卷的关联，提交后按学生隐藏、查看回答及关闭后撤下')
}

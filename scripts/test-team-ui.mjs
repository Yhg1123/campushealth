// 【前端测试】【体检分工】在不同浏览器上下文中核对多人分项登记与归档流程。
// 使用独立的空测试库，全程通过四个隔离的浏览器上下文操作。
import {isolatedEnvironment} from './test-environment.mjs'
import {root} from './build.mjs'
import {createRequire} from 'node:module'
import {randomBytes} from 'node:crypto'
import {join} from 'node:path'
import assert from 'node:assert/strict'
import {mkdir} from 'node:fs/promises'
const {chromium}=createRequire(import.meta.url)(process.env.PLAYWRIGHT_MODULE||'playwright')
const output=join(root,'frontend','test-results')
const initialPassword='Test'+randomBytes(14).toString('hex')+'1'
const environment=await isolatedEnvironment({initialPassword})
let browser,page
const errors=[]
const button=(p,name)=>p.getByRole('button',{name,exact:true})
const workspace=async p=>(await p.request.get(environment.url+'api/workspace')).json()
const shot=async name=>page.screenshot({path:join(output,'server-team-'+name+'.png')})
async function login(id,mobile=false){
  const p=await browser.newPage({viewport:mobile?{width:390,height:844}:{width:1440,height:1024},locale:'zh-CN',reducedMotion:'reduce'})
  page=p
  p.setDefaultTimeout(9000)
  p.on('pageerror',e=>errors.push(e.message))
  await p.goto(environment.url)
  await p.locator('[name=username]').fill('DEMO-'+id)
  await p.getByLabel('登录密码').fill(initialPassword)
  await button(p,'登录平台').click()
  await p.locator('.app-shell').waitFor()
  return p
}
async function open(p,path){
  page=p
  await p.goto(environment.url+'#/'+path)
  await p.reload()
  await p.locator('.app-shell').waitFor()
}
async function submit(name){
  const form=page.getByRole('dialog')
  await button(form,name).click()
  await form.waitFor({state:'hidden'})
}
try{
  await mkdir(output,{recursive:true})
  browser=await chromium.launch({headless:true,...(process.env.CHROMIUM_EXECUTABLE?{executablePath:process.env.CHROMIUM_EXECUTABLE}:{})})
  const admin=await login('A001')
  const today=(await workspace(admin)).serverDate
  await open(admin,'admin/schedules')
  await button(admin,'新增排班').click()
  const form=admin.getByRole('dialog')
  await form.getByLabel('负责医生').selectOption('D001')
  for(const [field,value] of [['体检日期',today],['开始时间','00:00'],['结束时间','23:59']])await form.getByLabel(field).fill(value)
  await button(form,'按体检组').click()
  await form.getByLabel('体检组名称').fill('入学体检一组')
  await form.getByLabel('组员医生').selectOption('D002')
  const members=form.locator('.team-editor article')
  await button(members.first(),'身高').click()
  await button(members.first(),'体重').click()
  assert.ok(await button(members.last(),'身高').isDisabled())
  await button(members.last(),'口腔科').click()
  await shot('assign')
  await submit('保存')
  const slot=(await workspace(admin)).schedules.find(s=>s.team?.name==='入学体检一组')
  assert.equal(slot.team.members.length,2)
  console.log('PASS 管理员创建组别，分配两位医生，防止重复选择')
  const student=await login('S006',true)
  await open(student,'student/appointments')
  if(!await button(student,'按体检组').isVisible())await student.getByRole('button',{name:/^预约体检/}).click()
  const card=student.locator('[data-schedule-id="'+slot.id+'"]')
  await button(student,'按负责医生').click()
  assert.equal(await card.count(),0)
  await button(student,'按体检组').click()
  await student.getByLabel('体检组',{exact:true}).selectOption({label:slot.team.name})
  await card.click()
  assert.ok(await student.evaluate(()=>document.documentElement.scrollWidth<=innerWidth))
  await shot('booking')
  await button(student,'核对预约').click()
  await submit('提交预约')
  const ap=(await workspace(student)).appointments.find(a=>a.scheduleId===slot.id)
  await student.locator('.team-plan').getByText(/口腔科/).waitFor()
  console.log('PASS 学生手机端选择体检组，一次预约并查看分工')
  const lead=await login('D001')
  await open(lead,'doctor/appointments?appointment='+ap.id)
  const row=lead.locator('[data-doctor-booking="'+ap.id+'"]')
  await button(row,'确认预约').click()
  await submit('确认预约')
  await button(row,'核验到场').click()
  await submit('确认到场')
  const url='doctor/results?appointment='+ap.id
  const entry=async p=>{
    await open(p,url)
    await button(p.locator('.exam-guide-nav'),'录入本人项目').click()
    await p.locator('.exam-form').waitFor()
  }
  await entry(lead)
  await lead.locator('#exam-height').fill('171')
  await lead.locator('#exam-weight').fill('62')
  assert.equal(await lead.locator('#exam-oral').count(),0)
  await submit('提交本人项目')
  assert.ok(!(await workspace(student)).records.some(r=>r.sourceId===ap.id))
  const member=await login('D002',true)
  await entry(member)
  assert.equal(await member.locator('#exam-height').count(),0)
  await member.locator('#exam-oral').fill('口腔科分项记录')
  await member.locator('.exam-form').getByText(/已暂存/).waitFor()
  await shot('member')
  await submit('提交本人项目')
  console.log('PASS 组长到场核验，组内不同医生分项登记，提交前后无提前出报告')
  await open(lead,url)
  await button(lead.locator('.exam-guide-nav'),'审核并归档').click()
  await lead.getByRole('dialog').getByText('口腔科分项记录',{exact:true}).waitFor()
  await button(lead,'退回分项').click()
  await lead.getByLabel('退回给').selectOption('D002')
  await lead.getByLabel('退回原因').fill('请核对分项说明')
  await submit('确认退回')
  await open(member,url)
  await button(member.locator('.exam-guide-nav'),'修正本人项目').click()
  await member.getByText(/请核对分项说明/).waitFor()
  assert.equal(await member.locator('#exam-oral').inputValue(),'口腔科分项记录')
  await member.locator('#exam-oral').fill('核对后的分项记录')
  await submit('提交本人项目')
  await open(lead,url)
  await button(lead.locator('.exam-guide-nav'),'审核并归档').click()
  await lead.getByRole('dialog').getByText('核对后的分项记录',{exact:true}).waitFor()
  console.log('PASS 组长定向退回，原医生保留数据并修正后重新提交')
  await lead.locator('#group-summary').fill('全组检查项目已核对')
  await shot('review')
  await submit('确认汇总并归档')
  page=student
  await student.reload()
  await button(student,'查看本次体检结果').click()
  await student.locator('.contributors').getByText(/入学体检一组/).first().waitFor()
  assert.equal((await workspace(student)).records.filter(r=>r.sourceId===ap.id).length,1)
  assert.ok(await student.evaluate(()=>document.documentElement.scrollWidth<=innerWidth))
  assert.deepEqual(errors,[])
  console.log('PASS 组长汇总审核，学生端仅显示一份带分工记录的报告')
}catch(e){
  if(page)await shot('failure').catch(()=>{})
  throw e
}finally{
  await browser?.close()
  await environment.close()
}

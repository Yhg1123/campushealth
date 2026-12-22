// 【前端测试】【账号权限】核对侧栏账号入口、个人信息及相关弹窗。
const assert=require('node:assert/strict')
const path=require('node:path')

module.exports=async({pages,output,mark})=>{
 for(const [role,page] of Object.entries(pages)){
  const sidebar=page.locator('#app-sidebar')
  const account=sidebar.getByRole('region',{name:'我的账号'})
  const action=name=>account.getByRole('button',{name,exact:true})
  const before=page.viewportSize()
  const address=page.url()
  await page.setViewportSize({width:1280,height:720})
  await account.waitFor()
  assert.equal(await page.locator('.topbar-actions,.topbar .account,.topbar .doctor-availability').count(),0)
  for(const name of ['使用帮助','修改密码','退出登录'])assert.ok(await action(name).isVisible())
  assert.equal(await action('数据与备份').count(),role==='admin'?1:0)
  assert.equal(await account.locator('.doctor-availability').count(),role==='doctor'?1:0)
  const fits=()=>sidebar.evaluate(side=>{
    const nav=side.querySelector('.sidebar-navigation').getBoundingClientRect()
    const footer=side.querySelector('.sidebar-account').getBoundingClientRect()
    return nav.bottom<=footer.top+1 && footer.bottom<=innerHeight+1 &&
      Array.from(side.querySelectorAll('.sidebar-account button')).every(btn=>{
        const rect=btn.getBoundingClientRect()
        return rect.left>=0 && rect.right<=footer.right+1 && btn.scrollWidth<=btn.clientWidth+1
      })
  })
  assert.ok(await fits(),role+' 账号区与业务导航不能重叠')
  await sidebar.screenshot({path:path.join(output,'server-sidebar-account-'+role+'.png')})
  await action('使用帮助').click()
  const help=page.getByRole('dialog',{name:'校园健康服务帮助'})
  const firstTopic={student:'怎么找医生、预约体检？',doctor:'怎么确认预约、核验学生到场？',admin:'怎么创建账号、分配医生和科室？'}
  assert.equal(await help.locator('[aria-expanded=true]').innerText(),firstTopic[role])
  for(const other of Object.keys(firstTopic).filter(key=>key!==role)){
    assert.equal(await help.getByText(firstTopic[other],{exact:true}).count(),0)
  }
  await help.getByRole('button',{name:/怎么修改密码/}).press('Enter')
  assert.equal(await help.locator('ol:visible').count(),1)
  assert.match(await help.locator('ol:visible').innerText(),/左侧栏底部/)
  await page.keyboard.press('Escape')
  await help.waitFor({state:'hidden'})
  assert.equal(await action('使用帮助').evaluate(button=>document.activeElement===button),true)
  assert.equal(page.url(),address)
  await action('退出登录').click()
  await page.getByRole('dialog').getByRole('button',{name:'取消',exact:true}).click()
  await page.getByRole('dialog').waitFor({state:'hidden'})
  assert.equal(page.url(),address)
  await sidebar.getByRole('button',{name:'收起侧栏'}).click()
  await page.setViewportSize({width:960,height:540})
  await account.locator('.tools button[title="修改密码"]').waitFor()
  assert.ok(await fits(),role+' 短屏收起侧栏仍显示账号操作')
  await action('修改密码').press('Enter')
  await page.locator('#account-password-form').waitFor()
  await page.getByRole('dialog').getByRole('button',{name:'取消',exact:true}).click()
  await page.locator('#account-password-form').waitFor({state:'hidden'})
  await sidebar.getByRole('button',{name:'展开侧栏'}).click()
  await page.setViewportSize(before)
  assert.equal(page.url(),address)
 }
 mark('学生、医生和管理员共用左栏账号入口，短屏收起可改密、取消退出保留原页面')
 mark('使用帮助按角色展示，键盘切换问题和关闭后保留原页与焦点')
}

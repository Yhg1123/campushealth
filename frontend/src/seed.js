// 【前端】【预置资料】提供课程示例数据与日期辅助函数，实际工作台数据由后端返回。
export const DEMO_DAY = '2026-11-29'
export const dateAfter = n => { const d=new Date(`${DEMO_DAY}T12:00:00`);d.setDate(d.getDate()+n);return d.toISOString().slice(0,10) }
const createData = () => ({
  profile:{id:'S001',name:'翁子衡',studentNo:'DEMO-S001',className:'统本软件2406班',phone:'138****2601',gender:'男',birth:'2006-04-12',allergy:'未登记',emergency:'家属 · 139****8502'},
  users:[{id:'S001',name:'翁子衡',number:'DEMO-S001',role:'学生',department:'统本软件2406班',phone:'138****2601',enabled:true},{id:'S002',name:'徐锦康',number:'DEMO-S002',role:'学生',department:'统本软件2406班',phone:'138****1032',enabled:true},{id:'S003',name:'冯靖宸',number:'DEMO-S003',role:'学生',department:'统本软件2406班',phone:'139****0853',enabled:false},{id:'D001',name:'校医测试账号',number:'DEMO-D001',role:'医生',department:'校园健康服务中心',phone:'029-88886001',enabled:true},{id:'D002',name:'协作医生测试账号',number:'DEMO-D002',role:'医生',department:'西安综合医院',phone:'029-88886002',enabled:true},{id:'A001',name:'系统管理员',number:'DEMO-A001',role:'管理员',department:'健康服务管理办公室',phone:'029-88886003',enabled:true}],
  hospitals:[{id:'H001',name:'校园健康服务中心',address:'校园综合服务楼一层',phone:'029-88886001',hours:'周一至周五 08:30–17:30',enabled:true},{id:'H002',name:'西安综合医院',address:'校外协作医院体检中心',phone:'029-88886002',hours:'周一至周六 08:00–16:00',enabled:true},{id:'H003',name:'大学城健康服务站',address:'大学城服务区二层',phone:'029-88886005',hours:'周一至周五 09:00–17:00',enabled:false}],
  examTypes:[{id:'E001',name:'常规健康体检',description:'身高、体重、血压及常规健康检查',duration:45,preparation:'建议穿着宽松衣物，携带学生证。',enabled:true},{id:'E002',name:'入学健康体检',description:'入学所需的基础健康检查项目',duration:60,preparation:'按预约说明提前准备，空腹要求以体检中心通知为准。',enabled:true},{id:'E003',name:'专项健康复查',description:'根据医生建议进行指定项目复查',duration:30,preparation:'携带既往检查报告。',enabled:true}],
  schedules:[{id:'SC001',hospitalId:'H001',typeId:'E001',date:dateAfter(3),start:'08:30',end:'11:30',capacity:30,reserved:22,status:'开放'},{id:'SC002',hospitalId:'H001',typeId:'E001',date:dateAfter(3),start:'14:00',end:'16:30',capacity:20,reserved:14,status:'开放'},{id:'SC003',hospitalId:'H002',typeId:'E002',date:dateAfter(4),start:'08:00',end:'11:00',capacity:40,reserved:40,status:'开放'},{id:'SC004',hospitalId:'H001',typeId:'E003',date:dateAfter(5),start:'09:00',end:'11:00',capacity:15,reserved:4,status:'开放'},{id:'SC005',hospitalId:'H001',typeId:'E001',date:dateAfter(2),start:'08:30',end:'11:30',capacity:30,reserved:19,status:'开放'},{id:'SC006',hospitalId:'H002',typeId:'E001',date:dateAfter(6),start:'13:30',end:'16:00',capacity:25,reserved:10,status:'关闭'}],
  appointments:[{id:'YY20261201001',studentId:'S001',scheduleId:'SC005',status:'已确认',createdAt:'2026-11-28 10:32',reason:''},{id:'YY20261201002',studentId:'S002',scheduleId:'SC005',status:'待确认',createdAt:'2026-11-29 09:18',reason:''},{id:'YY20261118001',studentId:'S001',scheduleId:'SC001',status:'已完成',createdAt:'2026-11-17 14:10',examDate:'2026-11-18',reason:''},{id:'YY20261125001',studentId:'S001',scheduleId:'SC002',status:'已取消',createdAt:'2026-11-24 11:22',reason:'时间冲突'}],
  consultations:[{id:'QZ20261128001',studentId:'S001',subject:'最近作息不规律，想咨询如何调整',description:'最近一周睡得比较晚，白天有些疲倦，希望了解如何安排作息。',status:'进行中',doctorId:'D001',createdAt:'2026-11-28 15:20',messages:[{sender:'学生',content:'最近一周睡得比较晚，白天有些疲倦，希望了解如何安排作息。',at:'11-28 15:20'},{sender:'医生',content:'你好，可以先记录几天的入睡和起床时间，尽量固定作息。你目前每天大约睡多久？',at:'11-28 15:42'},{sender:'学生',content:'大约六小时，周末会睡得更久一些。',at:'11-29 09:16'}]},{id:'QZ20261129002',studentId:'S002',subject:'运动后膝盖不适，想咨询就诊安排',description:'昨天运动后膝盖有些不适，想了解应该到哪个科室就诊。',status:'待接诊',doctorId:null,createdAt:'2026-11-29 10:12',messages:[{sender:'学生',content:'昨天运动后膝盖有些不适，想了解应该到哪个科室就诊。',at:'11-29 10:12'}]},{id:'QZ20261112003',studentId:'S001',subject:'秋季运动与饮水习惯咨询',description:'想了解日常运动时如何补充水分。',status:'已结束',doctorId:'D001',createdAt:'2026-11-12 14:00',summary:'已完成日常运动与饮水习惯咨询，建议根据运动强度合理安排休息，持续不适时线下就诊。',messages:[{sender:'学生',content:'想了解日常运动时如何补充水分。',at:'11-12 14:00'},{sender:'医生',content:'可以少量、多次补充，结合天气、活动时间和个人情况调整。若有明显不适请到线下就诊。',at:'11-12 14:23'}]}],
  records:[{id:'JK003',studentId:'S001',type:'体检结果',title:'2026 秋季常规健康体检',date:'2026-11-18',sourceId:'YY20261118001',operator:'校医测试账号',summary:'基础测量结果已登记，详细内容可在档案中查看。',values:{height:'175',weight:'65',systolic:'116',diastolic:'75'}},{id:'JK002',studentId:'S001',type:'健康问诊',title:'秋季运动与饮水习惯咨询',date:'2026-11-12',sourceId:'QZ20261112003',operator:'校医测试账号',summary:'已完成日常运动与饮水习惯咨询，建议根据运动强度合理安排休息。'},{id:'JK001',studentId:'S001',type:'问卷评估',title:'健康生活习惯问卷',date:'2026-11-10',sourceId:'TJ20261110001',operator:'问卷评估服务',summary:'已根据审核通过的问卷答案整理生活习惯评估。'},{id:'JK004',studentId:'S002',type:'体检结果',title:'基础健康检查记录',date:'2026-11-20',sourceId:'YY-DEMO-002',operator:'校医测试账号',summary:'基础体检记录。',values:{height:'162',weight:'52',systolic:'110',diastolic:'72'}}],
  surveys:[{id:'WJ001',assessmentEnabled:true,title:'大学生健康生活习惯问卷',description:'了解睡眠、运动和饮食习惯，帮助你关注日常健康。',version:2,status:'已发布',start:'2026-11-20',end:'2026-12-15',reviewerId:'D001',questions:[{id:'q1',title:'最近一周，你平均每天睡眠多久？',type:'单选',required:true,options:['少于6小时','6至8小时','8小时以上']},{id:'q2',title:'最近一周，你进行中等强度运动的频率是？',type:'单选',required:true,options:['基本没有','每周1至2次','每周3次及以上']},{id:'q3',title:'你希望改善哪些生活习惯？',type:'多选',required:true,options:['规律作息','增加运动','均衡饮食','放松心情']},{id:'q4',title:'还有什么健康方面的困扰或建议？',type:'文本',required:false,options:[]}]},{id:'WJ002',title:'校园健康服务体验调查',description:'分享你对校园体检与健康服务的使用体验。',version:1,status:'已发布',start:'2026-11-25',end:'2026-12-20',reviewerId:'D001',questions:[{id:'q1',title:'你对校园健康服务的整体体验如何？',type:'单选',required:true,options:['满意','基本满意','需要改进']},{id:'q2',title:'你更关注哪些服务？',type:'多选',required:true,options:['体检预约','健康问诊','健康档案','健康宣教']},{id:'q3',title:'你希望我们改进什么？',type:'文本',required:false,options:[]}]},{id:'WJ003',title:'冬季健康知识与防护调查',description:'冬季健康主题问卷，正在完善题目。',version:1,status:'草稿',start:'2026-12-01',end:'2026-12-31',reviewerId:'D001',questions:[{id:'q1',title:'你是否了解冬季常见健康防护知识？',type:'单选',required:true,options:['了解','部分了解','不了解']}]}],
  submissions:[{id:'TJ20261129001',surveyId:'WJ001',studentId:'S002',version:2,status:'待审核',createdAt:'2026-11-29 09:45',answers:{q1:'6至8小时',q2:'每周1至2次',q3:['增加运动','均衡饮食'],q4:'希望了解更多适合学生的运动方式。'},comment:''},{id:'TJ20261110001',surveyId:'WJ001',studentId:'S001',version:1,status:'已通过',createdAt:'2026-11-10 15:30',answers:{q1:'6至8小时',q2:'每周1至2次',q3:['规律作息','增加运动'],q4:''},comment:'资料已核对。'}],
  assessments:[{id:'PG001',studentId:'S001',submissionId:'TJ20261110001',date:'2026-11-10',score:75,level:'持续关注',rule:'生活习惯参考规则 V1',risk:'建议关注规律作息和日常运动',explanation:'根据问卷中睡眠与运动相关答案生成，供查看评估结果与依据。',status:'已归档'}],
  rules:[{id:'R001',name:'生活习惯参考规则',scoringMethod:'option-index-v1',type:'评级规则',version:1,enabled:true,description:'按已保存的问卷答案生成生活习惯参考分值。'},{id:'R002',name:'资料完整性与关注提示',type:'风险提示',version:1,enabled:true,description:'资料不足时提示补充；保留已命中的评分依据说明。'}],
  banners:[{id:'B001',title:'把健康，放进你的校园日常',subtitle:'便捷预约 · 及时沟通 · 记录每一次健康变化',theme:'teal',sort:1,enabled:true},{id:'B002',title:'秋冬季健康生活指南',subtitle:'规律作息，适量运动，给自己多一点关心',theme:'blue',sort:2,enabled:true}],
  logs:[{id:'L003',action:'审核问卷',target:'TJ20261110001',operator:'校医测试账号',at:'2026-11-29 10:20',result:'成功'},{id:'L002',action:'确认体检预约',target:'YY20261201001',operator:'系统管理员',at:'2026-11-28 11:05',result:'成功'},{id:'L001',action:'发布问卷 V2',target:'WJ001',operator:'系统管理员',at:'2026-11-20 09:30',result:'成功'}]
})
export function createSeed() {
  const data = createData()
  data.assessments[0].score=50
  const names = ['翁子衡','徐锦康','冯靖宸','刘勇志','王子煜','陈键']
  for (let i=0;i<6;i++) {
    const id='S'+String(i+1).padStart(3,'0')
    const existing=data.users.find(u=>u.id===id)
    const student={id,name:names[i],number:'DEMO-'+id,role:'学生',department:'统本软件2406班',phone:'未填写',enabled:true}
    if(existing)Object.assign(existing,student);else data.users.push(student)
  }
  Object.assign(data.profile,{name:names[0],className:'统本软件2406班',phone:'未填写',gender:'未填写',birth:'',allergy:'未填写',emergency:'未填写'})
  data.users.find(u=>u.id==='D001').hospitalId='H001'
  data.users.find(u=>u.id==='D002').hospitalId='H002'
  data.users.find(u=>u.id==='A001').name=names[0]
  data.schedules.push({id:'SC-HISTORY',hospitalId:'H001',typeId:'E001',date:'2026-11-18',start:'08:30',end:'11:30',capacity:30,reserved:0,status:'关闭'})
  data.appointments.find(a=>a.status==='已完成').scheduleId='SC-HISTORY'
  data.appointments.push({id:'YY20261129004',studentId:'S003',scheduleId:'SC003',status:'已确认',createdAt:'2026-11-28 15:00',reason:''})
  data.schedules.find(s=>s.id==='SC003').capacity=1
  for(const record of data.records){record.title='测试数据 · '+record.title;record.summary='课程测试数据：'+record.summary}

  data.schedules.push({id:'SC007',hospitalId:'H001',typeId:'E001',date:DEMO_DAY,start:'14:00',end:'16:30',capacity:30,reserved:1,status:'开放'})
  data.appointments.unshift({id:'YY20261129003',studentId:'S002',scheduleId:'SC007',status:'已确认',createdAt:'2026-11-28 16:10',reason:''})
  for (const submission of data.submissions) {
    const survey = data.surveys.find(item => item.id === submission.surveyId)
    submission.questionSnapshot = JSON.parse(JSON.stringify(survey.questions))
    submission.surveySnapshot = {title: survey.title, assessmentEnabled: !!survey.assessmentEnabled, reviewerId: survey.reviewerId, version: submission.version}
  }
  for(const schedule of data.schedules)schedule.reserved=data.appointments.filter(a=>a.scheduleId===schedule.id&&['待确认','已确认'].includes(a.status)).length
  return data
}

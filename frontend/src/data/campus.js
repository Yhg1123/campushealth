/**
 * 校园健康服务展示数据
 * 说明：轮播图走 banner 接口（管理员可在「轮播图管理」维护），
 * 本文件提供兜底轮播、服务入口、校园健康活动与健康宣传内容，
 * 均为展示型内容，后续如需后台维护可按同结构替换为接口数据。
 */

/** 轮播兜底（接口无数据时使用，图片位于 public/banners） */
export const fallbackSlides = [
  {
    id: 'f1',
    title: '校医院体检预约已开放',
    remark: '在线选套餐、挑时段，审核通过后按预约时间到院体检',
    imageUrl: '/banners/banner1.png',
    linkUrl: '/student/appointment',
    tag: '体检服务'
  },
  {
    id: 'f2',
    title: '有不适，先问校医院医生',
    remark: '发热、过敏、肠胃不适等问题，可在健康问诊里留言等待医生回复',
    imageUrl: '/banners/banner2.png',
    linkUrl: '/student/consultation',
    tag: '在线问诊'
  },
  {
    id: 'f3',
    title: '每月健康问卷，了解自己的身体',
    remark: '填写作息、饮食与心理状态问卷，由医生给出个性化健康点评',
    imageUrl: '/banners/banner3.png',
    linkUrl: '/student/survey',
    tag: '健康问卷'
  }
]

/** 服务入口：学生端高频功能 */
export const serviceEntries = [
  { title: '体检预约', desc: '选套餐与时段', icon: 'Calendar', color: '#2f7ae5', bg: '#eaf2fe', path: '/student/appointment' },
  { title: '在线问诊', desc: '校医院医生答疑', icon: 'ChatDotRound', color: '#7a63f1', bg: '#f0edfe', path: '/student/consultation' },
  { title: '健康档案', desc: '历次体检指标', icon: 'Document', color: '#17a673', bg: '#e7f7f1', path: '/student/health-record' },
  { title: '症状自测', desc: '预测可能病种', icon: 'FirstAidKit', color: '#e35b5b', bg: '#fdecec', path: '/student/prediction' },
  { title: '健康问卷', desc: '填写并获点评', icon: 'EditPen', color: '#d78912', bg: '#fdf3e3', path: '/student/survey' },
  { title: '我的问卷', desc: '查看医生点评', icon: 'Notebook', color: '#0f9b8e', bg: '#e6f7f4', path: '/student/my-survey' },
  { title: '体检套餐', desc: '价格与项目对比', icon: 'List', color: '#2563b0', bg: '#eaf2fe', path: '/student/appointment' },
  { title: '个人资料', desc: '联系方式维护', icon: 'User', color: '#8d99ab', bg: '#f1f4f9', path: '/student/profile' }
]

/** 校园健康活动 */
export const activities = [
  {
    id: 'a1',
    title: '冬季流感疫苗接种专场',
    tag: '预防接种',
    tone: 'primary',
    date: '2026-12-19',
    time: '09:00 - 16:00',
    place: '校医院东区门诊楼 1 层',
    capacity: 300,
    joined: 214,
    hot: true,
    path: '/student/appointment',
    desc:
      '面向全校师生开放流感疫苗接种，携带学生证现场登记即可。接种前请确认近三天无发热、无急性感染，接种后留观 30 分钟。'
  },
  {
    id: 'a2',
    title: '期末季睡眠与压力管理小组',
    tag: '心理健康',
    tone: 'violet',
    date: '2026-12-22',
    time: '19:00 - 20:30',
    place: '大学生活动中心 302 团辅室',
    capacity: 30,
    joined: 26,
    hot: true,
    path: '/student/consultation',
    desc:
      '由心理健康教育中心老师带领，6 次小组活动帮助你识别压力信号、重建作息节奏。适合近期入睡困难、注意力下降的同学。'
  },
  {
    id: 'a3',
    title: '校园健康跑 · 每周三公里',
    tag: '运动健康',
    tone: 'success',
    date: '2026-12-23',
    time: '16:30 集合',
    place: '田径场东门',
    capacity: 120,
    joined: 68,
    path: '/student/health-record',
    desc:
      '体育学院与校医院联合发起，配速分组、随队医护保障。完赛记录可同步到健康档案，作为运动习惯参考。'
  },
  {
    id: 'a4',
    title: '食堂营养搭配现场咨询',
    tag: '营养膳食',
    tone: 'warning',
    date: '2026-12-26',
    time: '11:30 - 13:00',
    place: '第一食堂二层入口',
    capacity: 200,
    joined: 92,
    path: '/student/survey',
    desc:
      '临床营养师现场答疑：外卖多、蔬菜少、晚间加餐怎么调整？可带上近一周饮食记录，获得一份个性化搭配建议。'
  }
]

/** 健康宣传内容 */
export const articles = [
  {
    id: 'p1',
    category: '营养膳食',
    title: '一日三餐怎么吃，才不算「凑合」',
    summary: '食堂打菜的三个小原则：一掌心蛋白、两拳蔬菜、一拳主食，比算卡路里更实用。',
    minutes: 4,
    icon: 'Food',
    tone: 'success',
    content: [
      '很多同学的三餐问题是「结构不对」而不是「吃太多」：早餐只有碳水，午餐重油重盐，晚餐用零食代替。',
      '简单可执行的做法是用手掌估量——每餐一掌心优质蛋白（鸡蛋、瘦肉、豆制品、鱼虾），两拳蔬菜，一拳主食，其中一半换成粗粮。',
      '如果当天有体育课或训练，主食可以再加半拳；熬夜复习时准备无糖酸奶或坚果替代泡面，胃和睡眠都会更稳。'
    ],
    tips: ['早餐别只喝粥，加一个鸡蛋或一杯牛奶', '每天饮水 1500–1700ml，奶茶不算', '外卖优先选清蒸、炖煮，少选干锅与油炸']
  },
  {
    id: 'p2',
    category: '心理健康',
    title: '考前焦虑不是病，但需要被安放',
    summary: '心跳快、睡不着、反复想最坏结果，是身体在提醒你「压力超载」了。',
    minutes: 5,
    icon: 'Sunny',
    tone: 'violet',
    content: [
      '焦虑本身是正常的应激反应，适度焦虑能提升专注；当它开始影响睡眠、食欲和注意力时，就需要主动干预。',
      '最有效的第一步是「把担心写下来」：具体到「哪门课、哪个知识点、最坏会怎样、能做什么」，模糊的恐惧一旦变成清单，就变成可执行的任务。',
      '第二步是恢复生理节律：固定起床时间、白天晒 20 分钟太阳、睡前 1 小时离开屏幕。身体节律稳了，情绪才有落脚点。',
      '如果连续两周情绪低落、对什么都提不起兴趣，建议到心理健康教育中心或校医院心理科做一次评估，这不是「矫情」，而是常规的健康管理。'
    ],
    tips: ['4-7-8 呼吸：吸 4 秒、屏 7 秒、呼 8 秒，重复 4 轮', '把复习任务拆成 25 分钟一段，中间起身活动', '情绪崩溃时先联系信任的人，不要独自硬扛']
  },
  {
    id: 'p3',
    category: '运动健康',
    title: '久坐一天后，10 分钟就能救回来的颈腰',
    summary: '图书馆坐满 6 小时，颈肩僵硬、腰部酸胀？三个动作在座位上就能做。',
    minutes: 3,
    icon: 'Basketball',
    tone: 'primary',
    content: [
      '长时间低头看屏幕，会让颈椎承受数倍于头重的压力；久坐时髋屈肌缩短、臀肌失活，腰痛往往来自这里。',
      '每 45–60 分钟起身 2 分钟，是最有效的干预；配合三个动作：收下巴（改善头前伸）、坐姿转体（放松胸椎）、站姿髋前拉伸（缓解腰部紧张）。',
      '每周累计 150 分钟中等强度运动（快走、慢跑、游泳、球类）是基础线，把它拆成每天 20 分钟更容易坚持。'
    ],
    tips: ['屏幕上沿与眼睛齐平，减少低头角度', '单次久坐不超过 60 分钟', '运动后 10 分钟内补充水分与少量蛋白']
  },
  {
    id: 'p4',
    category: '季节防护',
    title: '冬季呼吸道疾病的四道防线',
    summary: '通风、洗手、口罩、疫苗——看似老生常谈，却是校园里最有效的一组组合拳。',
    minutes: 4,
    icon: 'Umbrella',
    tone: 'warning',
    content: [
      '冬季教室、宿舍门窗紧闭，人员密集，流感与支原体等呼吸道病原更容易传播。',
      '第一道防线是通风：每天开窗 2–3 次，每次 10–20 分钟，形成对流比开一条缝更有效。',
      '第二道是手卫生：饭前、外出回宿舍后洗手 20 秒以上；第三道是在人群密集或自己出现症状时规范佩戴口罩。',
      '第四道是疫苗：流感疫苗每年接种，接种后约两周产生保护力。出现持续高热、呼吸急促、精神差，应尽早就诊而不是硬扛。'
    ],
    tips: ['体温 ≥38.5℃ 持续一天建议就诊', '咳嗽掩住口鼻，纸巾用后即弃', '宿舍备一支体温计与口罩']
  }
]

/** 活动状态色（与全局 token 对齐） */
export const toneMap = {
  primary: { color: '#2f7ae5', bg: '#eaf2fe' },
  success: { color: '#17a673', bg: '#e7f7f1' },
  warning: { color: '#d78912', bg: '#fdf3e3' },
  violet: { color: '#7a63f1', bg: '#f0edfe' },
  danger: { color: '#e35b5b', bg: '#fdecec' }
}

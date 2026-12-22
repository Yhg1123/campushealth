// 【后端测试】【智能候诊】在隔离环境模拟正常、延迟和中断的模型回复，供接口与页面测试复用。
import http from 'node:http'

// Deterministic provider for isolated integration schemas. Never uses a real key.
export async function startAiTestProvider(){
 const calls=[]
 const server=http.createServer(async(request,response)=>{
  if(request.method!=='POST'||request.url!=='/chat/completions'){response.writeHead(404);response.end();return}
  let raw='';for await(const chunk of request)raw+=chunk
  const body=JSON.parse(raw);calls.push(body)
  const content=body.messages?.at(-1)?.content||''
  if(content.includes('AI_FIXTURE_SLOW'))await new Promise(done=>setTimeout(done,2200))
  if(content.includes('AI_FIXTURE_FAIL')){response.writeHead(503,{'Content-Type':'application/json'});response.end(JSON.stringify({error:'Isolated fixture failure'}));return}
  // 【后端测试】【健康食谱】使用固定三餐核对请求、回包和页面显示，不访问外部模型。
  const mealRequest=body.messages[0].content.includes('校园三餐搭配助手')
  const answer=mealRequest?JSON.stringify({
   breakfast:{name:'小米粥配玉米和红薯',ingredients:['小米粥 1 碗','玉米半根','红薯 1 个'],steps:['到早餐窗口点一碗小米粥，搭配蒸玉米和红薯。']},
   lunch:{name:'香菇鸡肉青菜饭',ingredients:['米饭 1 碗','香菇鸡肉 1 份','清炒时蔬 1 份'],steps:['在自选窗口点香菇鸡肉和时蔬。','米饭单独盛，按食量调整。']},
   dinner:{name:'番茄豆腐配杂粮饭',ingredients:['杂粮饭 1 碗','番茄豆腐 1 份','蒸南瓜 1 份'],steps:['选一份番茄豆腐，搭配杂粮饭和蒸南瓜。']}
  }):body.response_format?JSON.stringify({reply:'我先帮你整理信息，等待医生进一步了解。请补充以下三点：1）不适是从什么时候开始的？2）每次持续多久？3）目前还有其他不适吗？\n\n若方便，可以把最近几天的变化也记录下来。\n\n若有紧急不适，请立即寻求急救，不要等待在线回复。',doctorBrief:'主诉与时间线：学生咨询身体不适，起始时间需补充。\n已知事实：以本次学生原始消息为准。\n缺失资料：持续时间、变化和伴随不适。\n需人工核实：由负责医生核对，不作确定诊断。'}):'隔离测试摘要：请由医生核对学生原始资料。'
  if(body.stream){
   response.writeHead(200,{'Content-Type':'text/event-stream','Cache-Control':'no-cache'});response.flushHeaders()
   const frame=value=>response.write('data: '+JSON.stringify(value)+'\n\n')
   frame({choices:[{delta:{reasoning_content:'PRIVATE_INTERNAL_REASONING_NEVER_DISPLAY'},finish_reason:null}]})
   const chunks=answer.match(/.{1,18}/gs)||[]
   for(const text of chunks){if(response.destroyed)return;frame({choices:[{delta:{content:text},finish_reason:null}]});await new Promise(done=>setTimeout(done,content.includes('AI_FIXTURE_STREAM_SLOW')?180:12))}
   frame({choices:[{delta:{},finish_reason:content.includes('AI_FIXTURE_STREAM_TRUNCATED')?'length':'stop'}]})
   if(!content.includes('AI_FIXTURE_STREAM_BROKEN'))response.write('data: [DONE]\n\n')
   response.end();return
  }
  response.writeHead(200,{'Content-Type':'application/json'});response.end(JSON.stringify({choices:[{message:{content:answer},finish_reason:'stop'}]}))
 })
 await new Promise(done=>server.listen(0,'127.0.0.1',done))
 return{url:'http://127.0.0.1:'+server.address().port,calls,close:()=>new Promise(done=>server.close(done))}
}

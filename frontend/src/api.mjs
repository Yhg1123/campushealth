// 【前端】【接口请求】统一发送后端请求并处理会话信息、请求校验和错误提示。
let csrfToken=''
export const setCsrfToken=value=>{csrfToken=value||''}
export class ApiError extends Error{constructor(status,message){super(message);this.status=status}}
// 【前端】联调入口 · 系统整体接口整合与异常处理
export async function api(path,{method='GET',body,timeout=20000}={}){
 const multipart=typeof FormData!=='undefined'&&body instanceof FormData
 let response
 try{response=await fetch('/api'+path,{method,credentials:'same-origin',headers:{Accept:'application/json',...(body!==undefined&&!multipart?{'Content-Type':'application/json'}:{}),...(!['GET','HEAD'].includes(method)&&csrfToken?{'X-CSRF-Token':csrfToken}:{})},...(body!==undefined?{body:multipart?body:JSON.stringify(body)}:{}),signal:AbortSignal.timeout(timeout)})}
 catch(error){throw new ApiError(0,error.name==='TimeoutError'?'请求超时，请检查服务状态后重试。':'无法连接后端服务，请使用一键启动脚本启动整个项目。')}
 let result;try{result=await response.json()}catch{throw new ApiError(response.status,'后端响应格式异常，请检查服务日志。')}
 if(!response.ok){if(response.status===401&&path!=='/auth/login')window.dispatchEvent(new Event('campus-auth-expired'));throw new ApiError(response.status,result.message||'操作失败，请稍后重试。')}
 return result
}

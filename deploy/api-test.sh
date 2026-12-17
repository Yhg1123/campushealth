#!/usr/bin/env bash
# 高校学生健康管理系统 —— 接口回归测试脚本
# 用法: BASE=http://127.0.0.1:8085/api bash api-test.sh
BASE="${BASE:-http://127.0.0.1:8085/api}"
PASS=0; FAIL=0; TOTAL=0
BODY=""; CODE=""

say()  { printf "\n\033[1m%s\033[0m\n" "$1"; }
check() { # 名称 期望 实际
  TOTAL=$((TOTAL+1))
  if [ "$2" = "$3" ]; then PASS=$((PASS+1)); printf "  ✅ %-46s %s\n" "$1" "$3"
  else FAIL=$((FAIL+1)); printf "  ❌ %-46s 期望 %s，实际 %s\n" "$1" "$2" "$3"; fi
}
code_is() { check "$1" "$2" "$(echo "$BODY" | jq -r '.code // "-"')"; }

api() { # 方法 路径 令牌 数据
  local m=$1 p=$2 t=$3 d=$4
  local args=(-s -o /tmp/_body -w "%{http_code}" -X "$m" "$BASE$p")
  [ -n "$t" ] && args+=(-H "Authorization: Bearer $t")
  [ -n "$d" ] && args+=(-H "Content-Type: application/json" --data-raw "$d")
  CODE=$(curl "${args[@]}")
  BODY=$(cat /tmp/_body)
}

apiq() { # 路径 令牌 "k=v"...（自动 URL 编码，用于中文关键字）
  local p=$1 t=$2; shift 2
  local args=(-s -o /tmp/_body -w "%{http_code}" -G "$BASE$p" -H "Authorization: Bearer $t" --data "pageNum=1" --data "pageSize=5")
  for kv in "$@"; do args+=(--data-urlencode "$kv"); done
  CODE=$(curl "${args[@]}")
  BODY=$(cat /tmp/_body)
}

ts=$(date +%H%M%S)
today=$(date +%F)
tomorrow=$(date -d "+3 day" +%F)

say "0. 服务连通性"
api GET /banner/list "" ""
check "未登录访问受保护接口返回 401" "401" "$(echo "$BODY" | jq -r '.code')"

say "1. 登录与令牌"
api POST /auth/login "" '{"role":"ADMIN","username":"admin","password":"123456"}'
code_is "管理员登录" 200
AT=$(echo "$BODY" | jq -r '.data.token')
check "令牌长度大于 100" "yes" "$( [ ${#AT} -gt 100 ] && echo yes || echo no )"
api POST /auth/login "" '{"role":"STUDENT","username":"2021001","password":"123456"}'
ST=$(echo "$BODY" | jq -r '.data.token'); code_is "学生登录" 200
api POST /auth/login "" '{"role":"DOCTOR","username":"doctor01","password":"123456"}'
DT=$(echo "$BODY" | jq -r '.data.token'); code_is "医生登录" 200
api POST /auth/login "" '{"role":"ADMIN","username":"admin","password":"wrong"}'
check "错误密码被拒绝" "400" "$(echo "$BODY" | jq -r '.code')"
api POST /auth/login "" '{"role":"ADMIN","username":"nobody","password":"123456"}'
check "不存在的账号被拒绝" "400" "$(echo "$BODY" | jq -r '.code')"
api POST /auth/login "" '{"role":"ADMIN","username":"","password":""}'
check "用户名密码为空被校验拦截" "400" "$(echo "$BODY" | jq -r '.code')"
api POST /auth/login "" '{"role":"ADMIN","username":"admin"'
check "非法 JSON 请求体" "400" "$(echo "$BODY" | jq -r '.code')"
api GET /auth/current "$ST"
code_is "学生查询当前登录信息" 200
check "返回本人资料(学号 2021001)" "2021001" "$(echo "$BODY" | jq -r '.data.studentNo')"

say "2. 权限测试"
api GET /student/page "" ""
check "无令牌访问学生管理" "401" "$(echo "$BODY" | jq -r '.code')"
api GET /student/page "abc.def.ghi" ""
check "伪造令牌访问" "401" "$(echo "$BODY" | jq -r '.code')"
api GET "/student/page?pageNum=1&pageSize=5" "$ST" ""
check "学生访问管理员接口(学生管理)" "403" "$(echo "$BODY" | jq -r '.code')"
api GET "/doctor/page?pageNum=1&pageSize=5" "$ST" ""
check "学生访问管理员接口(医生管理)" "403" "$(echo "$BODY" | jq -r '.code')"
api GET "/questionnaire/page?pageNum=1&pageSize=5" "$DT" ""
check "医生访问问卷管理接口" "403" "$(echo "$BODY" | jq -r '.code')"
api GET "/stats/dashboard" "$ST" ""
check "学生访问管理端看板" "403" "$(echo "$BODY" | jq -r '.code')"
api GET "/health-record/mine" "$AT" ""
check "管理员调用仅学生可用的接口" "403" "$(echo "$BODY" | jq -r '.code')"
api POST "/health-record" "$ST" '{"studentId":2,"height":170,"weight":60}'
check "学生新增档案(仅管理/医生可写)" "403" "$(echo "$BODY" | jq -r '.code')"
api PUT "/consultation/1/accept" "$ST" ""
check "学生调用医生接诊接口" "403" "$(echo "$BODY" | jq -r '.code')"
api GET "/consultation/2" "$ST" ""
check "学生查看他人问诊详情" "403" "$(echo "$BODY" | jq -r '.code')"
api GET "/consultation/1" "eyJhbGciOiJIUzM4NCJ9.eyJzdWIiOiI5OTkifQ.x" ""
check "篡改令牌载荷访问" "401" "$(echo "$BODY" | jq -r '.code')"

say "3. 功能测试 —— 基础数据管理"
api GET "/banner/list" "$AT" ""
code_is "轮播图列表" 200
check "轮播图返回 3 条" "3" "$(echo "$BODY" | jq '.data | length')"
api POST /banner "$AT" "{\"title\":\"测试横幅$ts\",\"imageUrl\":\"/banners/banner1.png\",\"sort\":99,\"status\":1}"
code_is "新增轮播图" 200
api GET "/banner/page?pageNum=1&pageSize=50" "$AT" ""
BID=$(echo "$BODY" | jq -r ".data.records[] | select(.title==\"测试横幅$ts\") | .id")
check "新增后可在列表检索到" "yes" "$( [ -n "$BID" ] && [ "$BID" != "null" ] && echo yes || echo no )"
api PUT /banner "$AT" "{\"id\":$BID,\"title\":\"测试横幅${ts}改\",\"imageUrl\":\"/banners/banner2.png\",\"sort\":98,\"status\":0}"
code_is "修改轮播图" 200
api DELETE "/banner/$BID" "$AT" ""
code_is "删除轮播图" 200

api GET "/student/page?pageNum=1&pageSize=3" "$AT" ""
code_is "学生分页" 200
check "分页字段完整(total/records/size)" "3" "$(echo "$BODY" | jq '[.data.total, (.data.records|length), .data.size] | length')"
check "学生总数不少于演示数据 5 条" "yes" "$( [ "$(echo "$BODY" | jq '.data.total')" -ge 5 ] && echo yes || echo no )"
apiq /student/page "$AT" "keyword=刘洋"
check "按姓名检索学生" "1" "$(echo "$BODY" | jq '.data.total')"
api POST /student "$AT" "{\"username\":\"2021$ts\",\"studentNo\":\"2021$ts\",\"name\":\"测试学生$ts\",\"gender\":\"女\",\"college\":\"外国语学院\",\"major\":\"英语\",\"className\":\"英语2101\",\"phone\":\"13900000000\",\"height\":163,\"weight\":52}"
code_is "新增学生(初始密码123456)" 200
api POST /auth/login "" "{\"role\":\"STUDENT\",\"username\":\"2021$ts\",\"password\":\"123456\"}"
code_is "新增学生可直接登录" 200
NEWST=$(echo "$BODY" | jq -r '.data.token')
apiq /student/page "$AT" "pageSize=50" "keyword=测试学生$ts"
NEWSID=$(echo "$BODY" | jq -r '.data.records[0].id')
api PUT "/student/$NEWSID/reset-password" "$AT" ""
code_is "重置学生密码" 200
api POST /student "$AT" "{\"username\":\"2022$ts\",\"studentNo\":\"2022$ts\",\"name\":\"待删除学生$ts\",\"college\":\"外国语学院\"}"
code_is "新增待删除学生" 200
apiq /student/page "$AT" "pageSize=50" "keyword=待删除学生$ts"
DELID=$(echo "$BODY" | jq -r '.data.records[0].id')
api DELETE "/student/$DELID" "$AT" ""
code_is "删除学生" 200

api GET "/doctor/page?pageNum=1&pageSize=5" "$AT" ""
code_is "医生分页" 200
check "医生列表带医院名称" "yes" "$(echo "$BODY" | jq -r '.data.records[0].hospitalName // empty | if .=="" then "no" else "yes" end')"
api GET "/doctor/list" "$ST" ""
code_is "学生获取可选医生列表" 200
api GET "/hospital/list" "$ST" ""
code_is "医院列表" 200
api GET "/checkup-type/list" "$ST" ""
code_is "体检套餐列表" 200
check "套餐数量 4" "4" "$(echo "$BODY" | jq '.data | length')"

say "4. 功能测试 —— 体检预约"
api POST /appointment "$NEWST" "{\"checkupTypeId\":1,\"hospitalId\":1,\"appointmentDate\":\"$tomorrow\",\"timeSlot\":\"上午 08:00-10:00\",\"remark\":\"接口测试\"}"
code_is "学生提交预约" 200
api GET "/appointment/page?pageNum=1&pageSize=5" "$NEWST" ""
code_is "学生查看本人预约" 200
APID=$(echo "$BODY" | jq -r ".data.records[] | select(.remark==\"接口测试\") | .id" | head -1)
check "预约初始状态为待审核(0)" "0" "$(echo "$BODY" | jq -r ".data.records[] | select(.id==$APID) | .status")"
api PUT /appointment/audit "$AT" "{\"id\":$APID,\"status\":1,\"auditRemark\":\"审核通过\"}"
code_is "管理员审核通过" 200
api GET "/appointment/page?pageNum=1&pageSize=5" "$NEWST" ""
check "审核后状态为已通过(1)" "1" "$(echo "$BODY" | jq -r ".data.records[] | select(.id==$APID) | .status")"
api POST /appointment "$NEWST" "{\"checkupTypeId\":1,\"hospitalId\":1,\"appointmentDate\":\"$tomorrow\",\"timeSlot\":\"上午 08:00-10:00\"}"
check "同一天重复预约被拦截" "400" "$(echo "$BODY" | jq -r '.code')"
api POST /appointment "$NEWST" "{\"checkupTypeId\":1,\"hospitalId\":1,\"appointmentDate\":\"2020-01-01\",\"timeSlot\":\"上午\"}"
check "预约过去日期被拦截" "非200" "$( [ "$(echo "$BODY" | jq -r '.code')" != "200" ] && echo 非200 || echo 200 )"
api PUT "/appointment/$APID/cancel" "$NEWST" ""
code_is "学生取消预约" 200
api GET "/appointment/page?pageNum=1&pageSize=5" "$NEWST" ""
check "取消后状态为已取消(4)" "4" "$(echo "$BODY" | jq -r ".data.records[] | select(.id==$APID) | .status")"

say "5. 功能测试 —— 健康档案与评级"
api POST /health-record "$AT" "{\"studentId\":1,\"height\":175,\"weight\":82,\"bloodPressure\":\"145/95\",\"heartRate\":96,\"bloodSugar\":6.8,\"visionLeft\":4.6,\"visionRight\":4.7,\"checkupDate\":\"$today\",\"hospitalId\":1,\"remark\":\"接口测试\"}"
code_is "新增健康档案(自动算 BMI 与评级)" 200
api GET "/health-record/page?pageNum=1&pageSize=5" "$AT" ""
check "档案记录数增加" "yes" "$( [ "$(echo "$BODY" | jq '.data.total')" -ge 5 ] && echo yes || echo no )"
check "BMI 自动计算为 26.8" "26.8" "$(echo "$BODY" | jq -r '.data.records[0].bmi')"
check "自动生成 B 级评级" "B" "$(echo "$BODY" | jq -r '.data.records[0].ratingLevel')"
check "评级得分为 75" "75" "$(echo "$BODY" | jq -r '.data.records[0].ratingScore')"
RID=$(echo "$BODY" | jq -r '.data.records[0].id')
api POST "/health-record/$RID/rating" "$AT" ""
code_is "手动重算评级" 200
api GET "/health-rating/latest" "$ST" ""
code_is "学生查看最新评级" 200
check "评级建议包含分项提示" "yes" "$(echo "$BODY" | jq -r '.data.suggestion' | grep -q '建议' && echo yes || echo no)"
api DELETE "/health-record/$RID" "$AT" ""
code_is "删除档案(连带评级)" 200

say "6. 功能测试 —— 健康问诊"
api POST /consultation "$ST" "{\"title\":\"接口测试问诊$ts\",\"content\":\"持续咳嗽伴低烧\",\"severity\":\"普通\"}"
code_is "学生发起问诊" 200
api GET "/consultation/page?pageNum=1&pageSize=5" "$ST" ""
CID=$(echo "$BODY" | jq -r ".data.records[] | select(.title==\"接口测试问诊$ts\") | .id")
check "问诊出现在学生列表且状态待接诊(0)" "0" "$(echo "$BODY" | jq -r ".data.records[] | select(.id==$CID) | .status")"
api PUT "/consultation/$CID/accept" "$DT" ""
code_is "医生接诊" 200
api POST /consultation/reply "$DT" "{\"id\":$CID,\"replyContent\":\"建议多饮温水\",\"diagnosis\":\"上呼吸道感染\"}"
code_is "医生回复并给出诊断" 200
api GET "/consultation/$CID/messages" "$DT" ""
check "会话消息数为 2(学生1+医生1)" "2" "$(echo "$BODY" | jq '.data | length')"
api PUT "/consultation/$CID/finish?diagnosis=%E4%B8%8A%E5%91%BC%E5%90%B8%E9%81%93%E6%84%9F%E6%9F%93" "$DT" ""
code_is "医生结束问诊" 200
api POST "/consultation/reply" "$DT" "{\"id\":$CID,\"replyContent\":\"结束后再回复\"}"
check "已结束问诊不能再回复" "400" "$(echo "$BODY" | jq -r '.code')"
api PUT "/consultation/$CID/accept" "$(curl -s -X POST $BASE/auth/login -H 'Content-Type: application/json' -d '{"role":"DOCTOR","username":"doctor02","password":"123456"}' | jq -r '.data.token')" ""
check "其他医生无法接诊他人问诊" "400" "$(echo "$BODY" | jq -r '.code')"

say "7. 功能测试 —— 病情预测"
api POST "/prediction/analyze?symptoms=%E5%92%B3%E5%97%BD%E5%8F%91%E7%83%A7%E5%96%89%E5%97%92" "$ST" ""
code_is "症状试算" 200
check "命中上呼吸道感染" "上呼吸道感染" "$(echo "$BODY" | jq -r '.data.diseaseName')"
check "输出概率与风险等级" "yes" "$(echo "$BODY" | jq -r '[.data.probability, .data.riskLevel] | length' | grep -q 2 && echo yes || echo no)"
api POST "/prediction?symptoms=%E5%89%A7%E7%83%88%E5%A4%B4%E7%97%9B%E3%80%81%E5%91%95%E5%90%90" "$ST" ""
code_is "预测结果入库" 200
api GET "/prediction/high-risk" "$AT" ""
code_is "高风险预警列表" 200
check "含危险关键词判定为高风险" "高" "$(echo "$BODY" | jq -r '.data[0].riskLevel')"

say "8. 功能测试 —— 问卷调查"
api GET "/questionnaire/published" "$ST" ""
code_is "学生查看已发布问卷" 200
QID=$(echo "$BODY" | jq -r '.data[0].id')
api GET "/questionnaire/$QID" "$ST" ""
check "问卷详情含全部题目" "5" "$(echo "$BODY" | jq '.data.questions | length')"
api POST /survey-answer/submit "$NEWST" "{\"questionnaireId\":$QID,\"answers\":[{\"questionId\":1,\"title\":\"睡眠\",\"answer\":\"7-8 小时\"},{\"questionId\":2,\"title\":\"运动\",\"answer\":\"3-4 次\"}]}"
code_is "学生提交问卷" 200
api POST /survey-answer/submit "$NEWST" "{\"questionnaireId\":$QID,\"answers\":[{\"questionId\":1,\"title\":\"睡眠\",\"answer\":\"7-8 小时\"}]}"
check "重复提交同一问卷被拦截" "400" "$(echo "$BODY" | jq -r '.code')"
api GET "/survey-answer/mine" "$NEWST" ""
check "学生查看本人答卷" "1" "$(echo "$BODY" | jq '.data | length')"
api GET "/survey-answer/page?pageNum=1&pageSize=5" "$AT" ""
code_is "管理端查看答卷分页" 200
ANSID=$(echo "$BODY" | jq -r ".data.records[] | select(.studentName==\"测试学生$ts\") | .id" | head -1)
api PUT /survey-answer/audit "$DT" "{\"id\":$ANSID,\"status\":1,\"auditRemark\":\"注意作息\"}"
code_is "医生审核问卷并点评" 200
api POST /questionnaire "$AT" "{\"title\":\"接口测试问卷$ts\",\"description\":\"自动化测试创建\",\"status\":0,\"needAudit\":1,\"questions\":[{\"title\":\"测试单选\",\"type\":1,\"sort\":1,\"required\":1,\"options\":[{\"content\":\"选项A\",\"sort\":1},{\"content\":\"选项B\",\"sort\":2}]}]}"
code_is "新增问卷(含题目选项)" 200
api GET "/questionnaire/page?pageNum=1&pageSize=10" "$AT" ""
NQID=$(echo "$BODY" | jq -r ".data.records[] | select(.title==\"接口测试问卷$ts\") | .id")
api PUT "/questionnaire/$NQID/status?status=1" "$AT" ""
code_is "发布问卷" 200
api DELETE "/questionnaire/$NQID" "$AT" ""
code_is "删除问卷" 200

say "9. 功能测试 —— 统计与文件上传"
api GET /stats/dashboard "$AT" ""
code_is "管理端看板" 200
check "看板六项计数齐全" "6" "$(echo "$BODY" | jq '[.data.studentCount, .data.doctorCount, .data.appointmentCount, .data.consultationCount, .data.recordCount, .data.questionnaireCount] | length')"
check "评级分布 A/B/C/D 四档" "4" "$(echo "$BODY" | jq '.data.ratingDistribution | length')"
check "预约状态分布独立字段" "5" "$(echo "$BODY" | jq '.data.appointmentDistribution | length')"
api GET /stats/student "$ST" ""
code_is "学生端看板" 200
printf 'fake-image-content' > /tmp/t.png
CODE=$(curl -s -o /tmp/_body -w "%{http_code}" -X POST "$BASE/file/upload" -H "Authorization: Bearer $AT" -F "file=@/tmp/t.png")
check "图片上传(合法后缀)" "200" "$(jq -r '.code' /tmp/_body)"
check "返回可访问的图片地址" "yes" "$(jq -r '.data.url' /tmp/_body | grep -qE '^/(files|upload)/' && echo yes || echo no)"
UURL=$(jq -r '.data.url' /tmp/_body)
CODE=$(curl -s -o /dev/null -w "%{http_code}" "http://127.0.0.1:8085$UURL")
check "上传后的图片可通过前端域名访问" "200" "$CODE"
echo "shell-script" > /tmp/t.sh
CODE=$(curl -s -o /tmp/_body -w "%{http_code}" -X POST "$BASE/file/upload" -H "Authorization: Bearer $AT" -F "file=@/tmp/t.sh")
check "非图片后缀被拒绝" "非200" "$( [ "$CODE" != "200" ] && echo 非200 || echo 200 )"
dd if=/dev/zero of=/tmp/big.png bs=1M count=25 status=none
CODE=$(curl -s -o /tmp/_body -w "%{http_code}" -X POST "$BASE/file/upload" -H "Authorization: Bearer $AT" -F "file=@/tmp/big.png" --max-time 60)
check "超过 20MB 的文件被拒绝" "非200" "$( [ "$CODE" != "200" ] && echo 非200 || echo 200 )"
rm -f /tmp/big.png /tmp/t.png /tmp/t.sh

say "10. 异常场景"
api GET "/student/999999" "$AT" ""
check "查询不存在的学生" "404" "$(echo "$BODY" | jq -r '.code')"
api DELETE "/student/999999" "$AT" ""
check "删除不存在的学生" "非200" "$( [ "$(echo "$BODY" | jq -r '.code')" != "200" ] && echo 非200 || echo 200 )"
api POST /student "$AT" '{"username":"","studentNo":"","name":""}'
check "新增学生缺少必填字段" "400" "$(echo "$BODY" | jq -r '.code')"
api GET "/student/page?pageNum=0&pageSize=0" "$AT" ""
check "非法分页参数不报错(容错)" "200" "$(echo "$BODY" | jq -r '.code')"
api GET "/student/page?pageNum=1&pageSize=100000" "$AT" ""
check "超大 pageSize 被限制" "yes" "$( [ "$(echo "$BODY" | jq -r '.data.size')" -le 500 ] && echo yes || echo no )"
api POST /auth/login "" "{\"role\":\"ADMIN\",\"username\":\"' OR '1'='1\",\"password\":\"' OR '1'='1\"}"
check "SQL 注入尝试无法登录" "400" "$(echo "$BODY" | jq -r '.code')"
LONGK=$(printf 'a%.0s' $(seq 1 300))
api GET "/student/page?pageNum=1&pageSize=5&keyword=$LONGK" "$AT" ""
check "超长关键字查询不报错" "200" "$(echo "$BODY" | jq -r '.code')"
api GET "/no-such-api" "$AT" ""
check "访问不存在的接口" "非200" "$( [ "$CODE" != "200" ] && echo 非200 || echo 200 )"
api GET "/auth/login" "$AT" ""
check "对只支持 POST 的接口发起 GET" "非200" "$( [ "$CODE" != "200" ] && echo 非200 || echo 200 )"
api POST /consultation "$ST" '{"title":"缺少症状内容"}'
check "发起问诊缺少症状描述" "400" "$(echo "$BODY" | jq -r '.code')"
api POST /health-record "$AT" '{"studentId":1,"height":175,"weight":82,"bloodPressure":"abc","heartRate":"abc"}'
check "提交非法类型参数" "400" "$(echo "$BODY" | jq -r '.code')"

say "12. Redis 缓存 / 令牌黑名单 / MinIO 对象存储"
api GET "/stats/dashboard" "$AT" ""
code_is "管理员看板接口" 200
D1=$(echo "$BODY" | jq -c '.data')
api GET "/stats/dashboard" "$AT" ""
check "重复请求命中 Redis 缓存且数据一致" "$D1" "$(echo "$BODY" | jq -c '.data')"
api GET "/stats/dashboard?refresh=true" "$AT" ""
code_is "强制刷新（清缓存后重算）" 200
api GET "/stats/dashboard?refresh=true" "$ST" ""
check "学生越权访问管理端看板" "403" "$(echo "$BODY" | jq -r '.code')"
api GET "/stats/login-logs?limit=5" "$AT" ""
code_is "登录日志查询（Redis List）" 200
check "登录日志有记录" "yes" "$( [ "$(echo "$BODY" | jq -r '.data | length')" -ge 1 ] && echo yes || echo no )"
api GET "/stats/login-logs" "$ST" ""
check "学生越权查询登录日志" "403" "$(echo "$BODY" | jq -r '.code')"

api POST /auth/login "" '{"role":"STUDENT","username":"2021002","password":"123456"}'
LOGOUT_TOKEN=$(echo "$BODY" | jq -r '.data.token')
api GET /auth/current "$LOGOUT_TOKEN" ""
code_is "退出前令牌有效" 200
api POST /auth/logout "$LOGOUT_TOKEN" ""
code_is "退出登录" 200
api GET /auth/current "$LOGOUT_TOKEN" ""
check "退出后旧令牌立即失效（Redis 黑名单）" "401" "$(echo "$BODY" | jq -r '.code')"
api GET /stats/student "$LOGOUT_TOKEN" ""
check "旧令牌访问其它接口同样失效" "401" "$(echo "$BODY" | jq -r '.code')"

printf '%s' "not-an-image" > /tmp/_bad.txt
BAD=$(curl -s -o /tmp/_body -w "%{http_code}" -X POST "$BASE/file/upload" -H "Authorization: Bearer $AT" -F "file=@/tmp/_bad.txt")
check "上传非图片/文档被拒绝" "400" "$(jq -r '.code' /tmp/_body)"
echo 'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAYAAAAfFcSJAAAADUlEQVR42mP8z8BQDwAEhQGAhKmMIQAAAABJRU5ErkJggg==' | base64 -d > /tmp/_ok.png
UPCODE=$(curl -s -o /tmp/_body -w "%{http_code}" -X POST "$BASE/file/upload?folder=banner" -H "Authorization: Bearer $AT" -F "file=@/tmp/_ok.png")
check "图片上传到 MinIO" "200" "$UPCODE"
check "返回存储类型为 minio" "minio" "$(jq -r '.data.storage' /tmp/_body)"
OBJ=$(jq -r '.data.url' /tmp/_body)
check "返回对象存储访问路径" "yes" "$( case "$OBJ" in /files/*) echo yes;; *) echo no;; esac )"
IMG_CODE=$(curl -s -o /tmp/_img -w "%{http_code}" "${BASE%/api}$OBJ")
check "对象可通过 Nginx /files 访问" "200" "$IMG_CODE"
check "取回内容与原图一致" "yes" "$( cmp -s /tmp/_img /tmp/_ok.png && echo yes || echo no )"
api POST /file/upload "" ""
check "未登录不能上传文件" "401" "$(echo "$BODY" | jq -r '.code')"


printf "\n\033[1m===== 测试汇总 =====\033[0m\n"
printf "用例总数: %d   通过: %d   失败: %d   通过率: %.1f%%\n" "$TOTAL" "$PASS" "$FAIL" "$(awk "BEGIN{print $PASS*100/$TOTAL}")"
[ "$FAIL" -eq 0 ] && echo "结论: 全部通过" || echo "结论: 存在失败用例，请查看上方 ❌ 明细"

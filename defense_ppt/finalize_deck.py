from pathlib import Path
import hashlib
import json
import shutil
import zipfile
from PIL import Image
from pptx import Presentation
from pptx.enum.shapes import MSO_SHAPE_TYPE

ROOT = Path(__file__).resolve().parent
DEST = Path('C:/Users/86178/OneDrive/Desktop/2026面向对象设计/高校学生健康管理系统大作业成果')
PPT = ROOT / '第七组_高校学生健康管理系统_课程答辩.pptx'
NOTES = [
    '各位老师好，我们是第七组。我们的选题是高校学生健康管理系统，使用Spring Boot与Vue作为技术方案。本次汇报围绕面向对象分析与设计展开，依次介绍选题、角色与模型、业务约束、前端成果，以及问题解决和课程收获。',
    '目前形成三类成果：StarUML建模源文件、设计报告和可运行的Vue前端。原始模型包含18张图，其中15张是UML图，另外3张是早期界面原型。数据库完成23张表的设计，前端包含25个工作页面和1个登录页。Spring Boot与MySQL部分仍属于后续实现和联调工作。',
    '我们从任务需求中梳理出预约、问诊和评估三条主线。预约关注时段、名额与状态的一致性；问诊关注消息和负责医生的关联；评估关注问卷版本与审核来源。共同目标是让角色责任清楚、业务状态明确、历史记录能够追溯。这些是设计目标，并非已经完成真实校园调研的统计结论。',
    '首先通过用例确定系统边界。学生处理本人健康业务，医生处理负责的问诊和授权记录，管理员维护资料、排班与规则。右侧以学生用例为例，include表示每次业务都需要执行的公共行为。登录作为受保护业务的前置条件，不把它画成每个用例的操作步骤。',
    '架构分为前端、访问控制、业务服务和数据存储。前端负责展示与交互，服务层承担预约、问诊、问卷等业务规则，存储层负责持久化和数据约束。目前已运行的是Vue前端；后端身份校验、权限控制、接口和数据库事务仍待实现，不能用前端页面隐藏来证明后端安全。',
    '类图围绕业务对象建立关系，而不直接把菜单当成类。一个学生可以拥有多条预约，每条预约对应一个排班；一条预约最多产生一份当前体检结果，结果记录录入医生。图中用私有属性、公开操作和多重性表达对象职责，汇报图保留关键内容，完整模型见StarUML源文件。',
    '预约状态分为待确认、已确认、已取消和已完成。管理员确认后按安排体检；取消必须满足当前状态和截止时间的条件，并且名额只释放一次。完成需要负责医生录入体检结果，同时更新档案。取消与完成都保留历史，避免直接删除记录造成来源丢失。',
    '顺序图重点说明预约的一致性设计。服务先识别请求号与有效预约，再在有名额时占额并保存预约；写入失败应整体回滚，重复请求返回原编号。占额和写单必须处于同一事务，并配合唯一性约束。这些是后端设计要求，当前前端演示尚未验证数据库并发正确性。',
    '问诊分为待接诊、进行中、已撤销和已结束。学生可在尚未接诊时撤销；医生接诊后绑定唯一负责关系，参与者在授权范围内追加消息。结束前填写病历摘要并加入学生健康档案，结束后只读查询，保留消息和来源关系，避免归档以后仍能随意修改。',
    '问卷采用版本化设计：编辑草稿、发布冻结、学生提交、医生审核，最后保存评估。退回时必须写明修改意见；通过审核后保留答案快照和规则版本，保证历史结果可解释。缺少评分依据时提示补充资料，不强行计算分值；这里的教学评估不作为医疗诊断。',
    '23张设计表按业务分成六类，数量分别是3、5、4、6、3、2。题目、选项和答案分开设计，便于表达多选等关系；业务记录保留唯一标识、状态、版本和来源编号。数据库设计与类模型对应，但不会机械地把每个界面组件都建成一张表，建表与迁移尚待后端阶段完成。',
    '这一页是实际Vue前端截图，使用本地演示数据。学生可以按医院、体检类型与日期筛选排班，查看余量后提交预约，满额时按钮禁用；我的预约中展示当前状态并保留取消历史。这验证了页面交互逻辑，实际服务端仍需要重新检查名额、重复预约和操作权限。',
    '医生端把问诊列表、消息记录和回复区域放在同一页面，并按待接诊、进行中和已结束分组。接诊后检查负责关系，结束前填写病历摘要，再向学生档案追加来源记录。当前演示通过共享状态模拟数据流，后续需要接口和事务保证跨端持久化一致性。',
    '管理员可以筛选问卷、查看提交数量，并编辑或发布草稿。发布后通过创建新版本调整题目，历史答案继续关联原版本，避免新题目覆盖旧答案的解释依据。这一页面与前面的问卷状态设计、版本字段和审核流程相互对应，截图来自实际前端而不是生成的界面示意图。',
    '验证分为主要交互、补充问题和生产构建三部分：25项主要检查通过，3项补充检查通过，生产构建的25个工作页面可以访问，在观察场景中没有未处理的页面脚本错误。范围仅限本地前端。后端接口、数据库事务、500用户性能和长期稳定性尚未验证，不能据此宣布完整系统验收通过。',
    '实现中主要修正了三个问题：密码输入缺少独立标签，补上可访问名称；修改资料后名称不同步，统一读取共享状态；没有评分依据的体验调查不应强行生成健康分，改为提示资料待补充。针对这三个问题的补充检查均已通过，也让我们认识到规则边界与界面细节需要一起验证。',
    '本页按六个业务模块给出小组建议分工，实际承担情况由组内确认。分工覆盖需求权限、预约状态、问诊档案、问卷审核、评估数据库，以及架构界面验证。课程收获是先统一术语，再联合检查状态与对象关系，并保留结果来源；这样模型、报告和页面才容易保持一致。',
    '本次已完成系统建模、报告和前端演示，并让主要对象、状态和页面相互对应。下一步将实现Spring Boot接口与MySQL存储，开展身份权限、事务并发、性能与稳定性验证。以上是第七组的汇报，感谢各位老师聆听，恳请批评指正。',
]

assert len(NOTES) == 18
specs = json.loads((ROOT / 'prompts.json').read_text(encoding='utf-8'))
notes_data = [{'slide': i+1, 'title': specs[i].get('title', '高校学生健康管理系统'), 'text': note} for i,note in enumerate(NOTES)]
(ROOT / 'speaker_notes.json').write_text(json.dumps(notes_data,ensure_ascii=False,indent=2),encoding='utf-8')
sections = ['第七组｜高校学生健康管理系统课程答辩讲稿', '建议先按实际语速排练，控制在约10分钟；第17页分工为建议安排。', '']
for entry in notes_data:
    sections += [f"第{entry['slide']:02d}页｜{entry['title']}", entry['text'], '']
(ROOT / '答辩讲稿.txt').write_text('\n'.join(sections),encoding='utf-8-sig')

prs = Presentation(PPT)
assert len(prs.slides) == 18
for i, slide in enumerate(prs.slides):
    slide.notes_slide.notes_text_frame.text = NOTES[i]
prs.core_properties.title = '第七组 高校学生健康管理系统课程答辩'
prs.core_properties.subject = '面向对象系统分析与设计'
prs.core_properties.author = '第七组：翁子衡、徐锦康、冯靖宸、刘勇志、王子煜、陈键'
prs.core_properties.keywords = '全图片PPT,StarUML,Vue,高校学生健康管理系统'
prs.core_properties.comments = '18页，每页一张完整图片；逐页讲稿在备注区。'
prs.save(PPT)

prs = Presentation(PPT)
hashes = []
for i,slide in enumerate(prs.slides,1):
    path = ROOT / 'slide_pngs_final' / f'P{i:02d}.png'
    with Image.open(path) as img:
        assert img.size == (1920,1080), (i,img.size)
    assert len(slide.shapes) == 1, i
    pic = slide.shapes[0]
    assert pic.shape_type == MSO_SHAPE_TYPE.PICTURE
    assert pic.left == pic.top == 0
    assert pic.width == prs.slide_width and pic.height == prs.slide_height
    h = hashlib.sha256(path.read_bytes()).hexdigest()
    assert hashlib.sha256(pic.image.blob).hexdigest() == h
    assert slide.notes_slide.notes_text_frame.text == NOTES[i-1]
    hashes.append(h)
assert len(set(hashes)) == 18
with zipfile.ZipFile(PPT) as z:
    assert z.testzip() is None
qa = {'slides':18,'aspect_ratio':'16:9','slide_image_size':[1920,1080], 'full_slide_pictures':18,'editable_content_shapes':0,'speaker_notes':18,'unique_slide_images':18,'pptx_sha256':hashlib.sha256(PPT.read_bytes()).hexdigest(),'evidence_pages':[4,6,7,8,9,12,13,14], 'visual_review':'逐页生成图及8张证据合成页已检查；全页预览已检查。', 'image_hashes':hashes}
(ROOT / '交付检查.json').write_text(json.dumps(qa,ensure_ascii=False,indent=2),encoding='utf-8')

DEST.mkdir(parents=True,exist_ok=True)
for source,name in [(PPT,PPT.name),(ROOT/'全页预览.png','第七组答辩PPT全页预览.png'),(ROOT/'答辩讲稿.txt','第七组答辩讲稿.txt')]:
    shutil.copy2(source,DEST/name)
pack = DEST / '第七组答辩PPT_逐页图片与讲稿.zip'
with zipfile.ZipFile(pack,'w',zipfile.ZIP_DEFLATED) as z:
    for path in sorted((ROOT/'slide_pngs_final').glob('P*.png')):
        z.write(path,'逐页图片/'+path.name)
    for name in ['答辩讲稿.txt','speaker_notes.json','outline.md','prompts.json','交付检查.json','全页预览.png']:
        z.write(ROOT/name,name)
    for path in sorted((ROOT/'evidence').glob('*')):
        z.write(path,'图与页面证据/'+path.name)
print(json.dumps({'pptx':str(DEST/PPT.name),'images_and_notes':str(pack),'slides':18,'notes':18,'size_MB':round(PPT.stat().st_size/1024**2,1)},ensure_ascii=False))

-- Only the known initial classroom fixture is corrected. User-created IDs use UUIDs.
UPDATE health_assessments
SET score=50,
    explanation='课程测试数据：使用提交时两道单选题的选项序号分别归一化后取均值，不对应临床量表。'
WHERE id='PG001' AND submission_id='TJ20261110001' AND score=75;

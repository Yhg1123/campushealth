import assert from 'node:assert/strict'
import {readdir} from 'node:fs/promises'

const migrations = new URL('../backend/src/main/resources/db/migration/', import.meta.url)

export async function assertDatabaseSchema({schema, databaseQuery}) {
  assert.match(schema, /^campus_health_test_[0-9a-f]{12}$/)

  const versions = (await readdir(migrations))
    .map(file => file.match(/^V(\d+)__.+\.sql$/)?.[1])
    .filter(Boolean)
    .sort((left, right) => Number(left) - Number(right))
  const installed = await databaseQuery(`
    SELECT version FROM ${schema}.flyway_schema_history
    WHERE version IS NOT NULL AND success=1 ORDER BY installed_rank`)
  assert.deepEqual(installed.trim().split(/\r?\n/), versions, '隔离库应执行全部版本迁移')

  const foreignKeys = await databaseQuery(`
    SELECT CONCAT(table_name,'.',column_name,'=',referenced_table_name,'.',referenced_column_name)
    FROM information_schema.key_column_usage
    WHERE table_schema='${schema}' AND referenced_table_name IS NOT NULL`)
  const relations = new Set(foreignKeys.trim().split(/\r?\n/))
  for (const relation of [
    'exam_schedules.type_id=exam_types.id',
    'exam_schedules.doctor_id=sys_users.id',
    'appointments.schedule_id=exam_schedules.id',
    'appointments.student_id=sys_users.id',
    'consultation_messages.consultation_id=consultations.id',
    'exam_results.appointment_id=appointments.id',
    'health_records.student_id=sys_users.id',
    'questionnaire_questions.questionnaire_id=questionnaires.id',
    'questionnaire_options.question_id=questionnaire_questions.id',
    'questionnaire_answers.submission_id=questionnaire_submissions.id',
  ]) assert.ok(relations.has(relation), `缺少外键 ${relation}`)

  const indexRows = await databaseQuery(`
    SELECT CONCAT(table_name,':',non_unique,':',GROUP_CONCAT(column_name ORDER BY seq_in_index))
    FROM information_schema.statistics WHERE table_schema='${schema}'
    GROUP BY table_name,index_name,non_unique`)
  const indexes = new Set(indexRows.trim().split(/\r?\n/))
  for (const index of [
    'sys_users:0:username',
    'appointment_slots:0:student_id,schedule_id',
    'consultation_messages:1:consultation_id,id',
    'health_records:1:student_id,record_date',
    'questionnaire_questions:0:questionnaire_id,question_code',
    'submission_slots:0:student_id,questionnaire_id,version',
  ]) assert.ok(indexes.has(index), `缺少索引 ${index}`)

  async function columnType(table, column) {
    return (await databaseQuery(`
      SELECT column_type FROM information_schema.columns
      WHERE table_schema='${schema}' AND table_name='${table}' AND column_name='${column}'`)).trim()
  }
  assert.equal(await columnType('exam_schedules','exam_date'), 'date')
  assert.equal(await columnType('exam_results','height'), 'decimal(6,2)')
  assert.equal(await columnType('questionnaire_answers','answer_json'), 'json')

  const unencodedAccounts = await databaseQuery(`
    SELECT COUNT(*) FROM ${schema}.sys_users
    WHERE CHAR_LENGTH(password_hash)<>60 OR LEFT(password_hash,3)<>'$2a'`)
  assert.equal(Number(unencodedAccounts), 0, '初始账号应保存 BCrypt 哈希')
  const fixtures = await databaseQuery(`
    SELECT
      (SELECT COUNT(*) FROM ${schema}.appointments a JOIN ${schema}.exam_schedules s ON s.id=a.schedule_id),
      (SELECT COUNT(*) FROM ${schema}.consultation_messages m JOIN ${schema}.consultations c ON c.id=m.consultation_id),
      (SELECT COUNT(*) FROM ${schema}.questionnaire_answers a
        JOIN ${schema}.questionnaire_submissions s ON s.id=a.submission_id WHERE s.is_simulated=TRUE)`)
  assert.ok(fixtures.trim().split('\t').length === 3 && fixtures.trim().split('\t').every(count => Number(count) > 0),
    '隔离库应包含关联完整的预约、问诊和问卷样例')
}

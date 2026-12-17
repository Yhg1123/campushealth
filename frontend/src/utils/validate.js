/**
 * 表单校验规则工厂
 * 统一各模块的提示文案与校验时机，避免每个页面各写一套正则与中文提示。
 */

export const patterns = {
  phone: /^1[3-9]\d{9}$/,
  idCard: /^\d{17}[\dXx]$/,
  email: /^[\w.-]+@[\w-]+(\.[\w-]+)+$/,
  /** 学号 / 工号：6-20 位数字 */
  account: /^\d{6,20}$/,
  /** 姓名：2-20 位中文、字母或间隔号 */
  name: /^[\u4e00-\u9fa5a-zA-Z·\s]{2,20}$/
}

/** 必填；label 用于生成「请输入学生姓名」这类提示 */
export function requiredRule(label, trigger = 'blur') {
  return { required: true, message: `请填写${label}`, trigger }
}

/** 下拉、日期等选择项用 change 触发更自然 */
export function requiredSelectRule(label) {
  return { required: true, message: `请选择${label}`, trigger: 'change' }
}

export function patternRule(pattern, message, trigger = 'blur') {
  return { pattern, message, trigger }
}

export function phoneRule(label = '手机号') {
  return { pattern: patterns.phone, message: `${label}格式不正确，请输入 11 位手机号`, trigger: 'blur' }
}

export function idCardRule() {
  return { pattern: patterns.idCard, message: '身份证号格式不正确', trigger: 'blur' }
}

export function emailRule() {
  return { pattern: patterns.email, message: '邮箱格式不正确', trigger: 'blur' }
}

export function lengthRule(label, min, max, trigger = 'blur') {
  return { min, max, message: `${label}长度需在 ${min}-${max} 个字符之间`, trigger }
}

export function numberRangeRule(label, min, max) {
  return {
    validator: (rule, value, callback) => {
      if (value === null || value === undefined || value === '') return callback()
      const num = Number(value)
      if (Number.isNaN(num)) return callback(new Error(`${label}必须为数字`))
      if (num < min || num > max) return callback(new Error(`${label}需在 ${min}-${max} 之间`))
      return callback()
    },
    trigger: 'blur'
  }
}

/** 文本域：至少输入若干字，避免「头疼」这类过于笼统的描述 */
export function minWordsRule(label, min, trigger = 'blur') {
  return {
    validator: (rule, value, callback) => {
      if (!value) return callback()
      const text = String(value).trim()
      if (text.length < min) return callback(new Error(`${label}至少 ${min} 个字`))
      return callback()
    },
    trigger
  }
}

/** 组合常用字段：学生姓名、手机号等 */
export const commonRules = {
  name: [requiredRule('姓名'), { pattern: patterns.name, message: '姓名需为 2-20 位中文或字母', trigger: 'blur' }],
  phone: [phoneRule('手机号')],
  account: [
    requiredRule('学号'),
    { pattern: patterns.account, message: '学号需为 6-20 位数字', trigger: 'blur' }
  ]
}

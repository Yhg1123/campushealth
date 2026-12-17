import { ElMessageBox } from 'element-plus'

/**
 * 统一的二次确认弹窗
 * - 取消 / 关闭 一律返回 false，调用方无需 try/catch
 * - 危险操作用红色主按钮，避免误点「确定」
 */
export function useConfirm() {
  async function confirm(message, options = {}) {
    const {
      title = '操作确认',
      type = 'warning',
      confirmText = '确定',
      cancelText = '取消',
      danger = false,
      ...rest
    } = options
    try {
      await ElMessageBox.confirm(message, title, {
        type,
        confirmButtonText: confirmText,
        cancelButtonText: cancelText,
        confirmButtonClass: danger ? 'is-danger' : '',
        closeOnClickModal: false,
        closeOnPressEscape: true,
        ...rest
      })
      return true
    } catch {
      return false
    }
  }

  async function confirmDelete(name, options = {}) {
    const label = name ? `「${name}」` : '该记录'
    return confirm(options.message || `删除${label}后不可恢复，确定继续吗？`, {
      title: '删除确认',
      type: 'warning',
      confirmText: '删除',
      danger: true,
      ...options
    })
  }

  return { confirm, confirmDelete }
}

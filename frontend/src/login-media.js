// 【前端】【登录轮播】提供登录背景图与预览素材，和校内活动海报分开管理。
import { bannerMedia } from './banner-media'

const backgrounds = {
  running: { src: '/images/campus-running.jpg', label: '校园晨跑', position: '44% 64%', mobilePosition: '35% center', shade: .46 },
  teal: { ...bannerMedia.teal, position: '65% center', mobilePosition: '68% center', shade: .58 },
  blue: { ...bannerMedia.blue, position: '70% center', mobilePosition: '70% center', shade: .5 }
}
export const loginOptions = Object.entries(backgrounds).map(([value, image]) => ({ value, label: image.label }))

export function loginScene(banner) {
  const preset = backgrounds[banner.theme] || backgrounds.running
  const media = banner.imageUrl
    ? { src: banner.imageUrl, position: 'center', mobilePosition: 'center', shade: .62 }
    : preset
  const lineLength = Math.max(banner.title.length, banner.secondLine.length, 7)
  const { src, position, mobilePosition, shade } = media
  return { ...banner, src, position, mobilePosition, shade, lineLength }
}

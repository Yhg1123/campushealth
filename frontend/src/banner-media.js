// 【前端】【活动海报】将工作台活动关联到对应的本地展示素材。
export const bannerMedia = Object.freeze({
  teal: { src: '/images/campus-care.webp', label: '校园健康服务' },
  blue: { src: '/images/autumn-wellness.webp', label: '秋冬健康生活' }
})

export const bannerImage = theme => (bannerMedia[theme] || bannerMedia.teal).src
export const bannerOptions = Object.entries(bannerMedia).map(([value, image]) => ({ value, label: image.label }))

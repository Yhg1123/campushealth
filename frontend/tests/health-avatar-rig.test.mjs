// 【前端测试】【健康画像】逐个模型核对旋转缩放后的手部位置、动作切换与眨眼。
import test, {describe} from 'node:test'
import assert from 'node:assert/strict'
import {readFile} from 'node:fs/promises'
import {Box3, Group} from 'three'
import {GLTFLoader} from 'three/addons/loaders/GLTFLoader.js'
import {MeshoptDecoder} from 'three/addons/libs/meshopt_decoder.module.js'
import {createHealthAvatarRig} from '../src/health-avatar-rig.mjs'

// 用实际发布的网格、蒙皮与骨骼验证动作。测试不依赖浏览器或显卡。
async function fixture(variant) {
  const bytes = await readFile(new URL(`../src/models/campus-${variant}.glb`, import.meta.url))
  const loader = new GLTFLoader().setMeshoptDecoder(MeshoptDecoder)
  const {scene:model} = await loader.parseAsync(bytes.buffer, '')
  const space = new Group()
  space.add(model)
  const bounds = new Box3().setFromObject(model)
  const scale = 1.88 / (bounds.max.y - bounds.min.y)
  model.scale.setScalar(scale)
  model.position.y = -bounds.min.y * scale
  const rig = createHealthAvatarRig(model, space)
  let time = 0
  function settle(pose, seconds = 2) {
    for (let i=0; i<seconds*60; i++) rig.update(pose, 1/60, time+=1/60, false)
  }
  settle('rest')
  return {rig, settle, point:rig.point, space}
}

for (const variant of ['male', 'female', 'neutral']) describe(variant, () => {
  test('体型缩放和旋转后，揉眼和扶膝的手部落点保持不变', async () => {
    const {rig, point, space} = await fixture(variant)
    for (const pose of ['sleep','knee']) {
      space.scale.setScalar(1)
      space.rotation.y = 0
      rig.update(pose, 1/60, 0, false)
      const hand = point('RightHand')
      space.rotation.y = 1.3
      for (const [width,height] of [[1.08,.94],[.92,1.035]]) {
        space.scale.set(width,height,width)
        rig.update(pose, 1/60, 0, false)
        assert.ok(hand.distanceTo(point('RightHand')) < .001, pose)
        assert.ok(Math.abs(rig.bones.RightHand.quaternion.length()-1) < .00001)
      }
    }
  })

  test('睡眠、活动、饮食姿态分别揉眼、伸臂和单手轻抚腹部', async () => {
    const {rig,settle,point} = await fixture(variant)
    const head = point('Head')
    settle('sleep')
    assert.ok(point('RightHand').distanceTo(point('RightEye')) < .17)
    assert.ok(point('Head').z > head.z+.06 && rig.bones.RightEye.scale.y < .2)
    settle('stretch')
    for (const side of ['Left','Right']) assert.ok(point(side+'Hand').z > point(side+'Arm').z+.38)
    settle('meals')
    assert.ok(point('LeftHand').distanceTo(point('Spine1')) < .25)
    assert.ok(point('RightHand').y < point('Spine1').y-.14)
    settle('rest')
    assert.ok(point('Head').distanceTo(head)<.002)
  })

  test('疲惫时持续低头、垂眼和前倾', async () => {
    const {rig,settle,point} = await fixture(variant)
    const head = point('Head'), upright = rig.bones.Head.quaternion.clone()
    settle('tired')
    const bowed = point('Head'), rotation = rig.bones.Head.quaternion.clone()
    assert.ok(bowed.z > head.z+.2)
    assert.ok(rotation.angleTo(upright) > .3)
    assert.ok(rig.bones.LeftEye.scale.y < .55)
    assert.ok(rig.bones.Smile.position.y < 0)
    settle('tired', 20)
    assert.ok(point('Head').distanceTo(bowed) < .001)
  })

  test('头部不适时抬手扶额，转到背面时手仍在额边', async () => {
    const {settle, point, space} = await fixture(variant)
    const neutral = point('RightHand')
    settle('head')
    assert.ok(point('RightHand').y > neutral.y+.6)
    const hand = point('RightHand')
    assert.ok(hand.distanceTo(point('Head')) < .24)
    space.rotation.y = Math.PI
    settle('head')
    assert.ok(hand.distanceTo(point('RightHand')) < .001)
  })

  test('腹部不适时双手捂腹', async () => {
    const {settle,point} = await fixture(variant)
    settle('abdomen')
    for (const name of ['LeftHand','RightHand']) assert.ok(point(name).distanceTo(point('Spine1')) < .27)
    assert.ok(point('LeftHand').distanceTo(point('RightHand')) < .15)
  })

  test('膝腿不适时屈膝并扶住膝盖', async () => {
    const {settle,point} = await fixture(variant)
    const neutral = point('RightLeg')
    settle('knee')
    assert.ok(point('RightLeg').y > neutral.y+.18)
    assert.ok(point('RightHand').distanceTo(point('RightLeg')) < .19)
  })

  test('紧张时双手扶头，反复切换后姿态没有偏移', async () => {
    const {rig,settle,point} = await fixture(variant)
    const neutral = Object.fromEntries(['Head','LeftHand','RightHand'].map(name => [name,point(name)]))
    settle('stress')
    for (const name of ['LeftHand','RightHand']) assert.ok(point(name).distanceTo(point('Head')) < .25)
    for (let i=0; i<5; i++) for (const pose of ['head','abdomen','tired','stress','knee','rest']) settle(pose)
    for (const [name,position] of Object.entries(neutral)) assert.ok(point(name).distanceTo(position) < .002)
    for (const bone of Object.values(rig.bones)) assert.ok(Math.abs(bone.quaternion.length()-1) < .00001)
  })

  test('恢复时自然展开手臂，眨眼遵循减少动态效果设置', async () => {
    const {rig,point,settle} = await fixture(variant)
    const span = () => point('LeftHand').distanceTo(point('RightHand'))
    const initial = span()
    settle('recover')
    assert.ok(span() > initial+.35)
    rig.update('recover', .05, 3.2, true)
    assert.ok(rig.bones.LeftEye.scale.y < .2)
    rig.update('recover', .05, 3.2, false)
    assert.equal(rig.bones.LeftEye.scale.y, 1)
  })
})

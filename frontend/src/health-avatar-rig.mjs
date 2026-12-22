// 【前端】【健康画像】驱动三维人物骨骼、手臂目标和表情，动作来源见 health-portrait.mjs。
import {Euler, MathUtils, Matrix4, Quaternion, Vector3} from 'three'

// 姿态以学生模型的站姿为基准。躯干分段弯曲，手腕目标随头、腹、膝的位置移动。
const poses = {
  rest:    {Spine2: [-.03, -.07, .02], Head: [.035, .14, -.055]},
  recover: {Spine: [-.035], Spine2: [-.065], Head: [-.075, -.09, .055]},
  tired:   {Spine: [.235], Spine1: [.195], Spine2: [.145], Neck: [.09], Head: [.37, .08, -.095]},
  sleep:   {Spine: [.10], Spine1: [.08], Spine2: [.085], Neck: [.065], Head: [.23, -.1, .12]},
  stretch: {Spine: [.045], Spine1: [.06], Spine2: [.04], Head: [-.09, .04, -.035]},
  meals:   {Spine: [.035], Spine2: [.025, -.05], Head: [.08, -.15, .06]},
  head:    {Spine1: [.06, 0, .055], Spine2: [.045], Head: [.14, -.09, .14]},
  abdomen: {Spine: [.22], Spine1: [.2], Spine2: [.105], Head: [.18, 0, -.09]},
  knee:    {Spine: [.32], Spine1: [.22, 0, .12], Spine2: [.15], Head: [.21, -.16], RightUpLeg: [-1.1], RightLeg: [1.57], RightFoot: [.18], LeftUpLeg: [0, 0, -.125]},
  stress:  {Spine: [.11], Spine1: [.13], Spine2: [.1], Neck: [.05], Head: [.18]}
}

const sides = ['Left', 'Right']
const vec = (x, y, z) => new Vector3(x, y, z)

function wristRotation(side, fingers, palm) {
  const y = fingers.normalize().negate()
  const z = palm.multiplyScalar(side === 'Left' ? -1 : 1).cross(y).normalize()
  const x = y.clone().cross(z)
  return new Quaternion().setFromRotationMatrix(new Matrix4().makeBasis(x, y, z))
}

export function createHealthAvatarRig(model, space) {
  const bones = {}
  model.traverse(node => { if (node.isBone) bones[node.name] = node })
  const base = Object.fromEntries(Object.entries(bones).map(([name, b]) => [name, b.quaternion.clone()]))
  const hands = {}
  const point = name => space.worldToLocal(bones[name].getWorldPosition(new Vector3()))
  // 逐级合成模型内部的旋转，避免从带有非等比体型缩放的世界矩阵中提取旋转。
  function localRotation(bone) {
    const rotation = new Quaternion()
    for (let node = bone; node && node !== space; node = node.parent) {
      rotation.premultiply(node.quaternion)
    }
    return rotation
  }

  function aim(bone, child, target) {
    const origin = point(bone.name)
    const rotation = new Quaternion().setFromUnitVectors(
      point(child.name).sub(origin).normalize(), target.sub(origin).normalize()
    ).multiply(localRotation(bone))
    bone.quaternion.copy(localRotation(bone.parent).invert().multiply(rotation))
  }

  // 两段逆向运动学，保持上下臂长度，用肘部朝向消除腕部目标的多解。
  function reach(side, goal, alpha) {
    const upper = bones[side + 'Arm'], lower = bones[side + 'ForeArm'], hand = bones[side + 'Hand']
    const current = hands[side] ??= goal
    current.target.lerp(goal.target, alpha)
    current.hint.lerp(goal.hint, alpha)
    current.rotation.slerp(goal.rotation, alpha)

    upper.quaternion.copy(base[upper.name])
    lower.quaternion.copy(base[lower.name])
    const root = point(upper.name), elbow = point(lower.name)
    const a = root.distanceTo(elbow), b = elbow.distanceTo(point(hand.name))
    const direction = current.target.clone().sub(root)
    const distance = MathUtils.clamp(direction.length(), Math.abs(a-b) + .001, a+b - .001)
    direction.normalize()
    const bend = current.hint.clone()
    bend.addScaledVector(direction, -bend.dot(direction)).normalize()
    const along = (a*a + distance*distance - b*b) / (2*distance)
    const height = Math.sqrt(Math.max(0, a*a - along*along))
    aim(upper, lower, root.clone().addScaledVector(direction, along).addScaledVector(bend, height))
    aim(lower, hand, root.clone().addScaledVector(direction, distance))
    hand.quaternion.copy(localRotation(lower).invert().multiply(current.rotation))
  }

  function armGoal(side, pose, breath, time) {
    const s = side === 'Left' ? 1 : -1
    const shoulder = point(side + 'Arm')
    const goal = (target, hint, fingers, palm) => ({target, hint, rotation:wristRotation(side, fingers, palm)})
    if (pose === 'sleep' && s < 0) {
      // 手掌随眼睛移动，停顿之后轻揉眼角。指尖与镜框留出间隙。
      const rub = .014*Math.sin(time*6)*Math.max(0, Math.cos(time*1.35))
      return goal(point('RightEye').add(vec(-.087+rub, -.108, .02)), vec(-1, -.55, .4),
        vec(.52, .87, .13), vec(.52, 0, -1))
    }
    if (pose === 'stretch') {
      // 双臂随呼吸向前舒展，保留肘部自然弯曲。
      return goal(shoulder.add(vec(s*(.06+.035*breath), .04+.13*breath, .48)), vec(s, -.65, -.3),
        vec(s*.13, .55, .85), vec(0, -.85, .55))
    }
    if (pose === 'meals' && s > 0) {
      return goal(point('Spine1').add(vec(.09, -.035, .188)), vec(1, -.7, -.3),
        vec(-1, -.18, .1), vec(0, .25, -1))
    }
    if (pose === 'stress' || (pose === 'head' && s < 0)) {
      return goal(point('Head').add(vec(s*.194, .041, .122)), vec(s*.52, -.7, 1),
        vec(-s*.22, 1, -.12), vec(-s, 0, -.45))
    }
    if (pose === 'abdomen') {
      return goal(point('Spine1').add(vec(s*.05, s > 0 ? -.015 : -.108, s > 0 ? .192 : .151)),
        vec(s, -.72, .18), vec(-s, -.21, .08), vec(0, .36, -1))
    }
    if (pose === 'knee' && s < 0) {
      return goal(point('RightLeg').add(vec(-.031, .102, .037)), vec(-1, .22, -.1),
        vec(.25, -.8, .55), vec(.3, -.5, -.65))
    }
    if (pose === 'recover') {
      return goal(shoulder.add(vec(s*(.36 + breath*.038), -.34, .16)), vec(s, 0, -1),
        vec(s*.67, -.69, .26), vec(-s, 0, 1))
    }
    const tired = pose === 'tired' || pose === 'sleep'
    const depth = tired ? .06 : .11 + s*.045 + breath*.009
    return goal(shoulder.add(vec(s*(tired ? .043 : .089), -.51, depth)), vec(s*.28, 0, -1),
      vec(-s*.09, -1, .22), vec(-s, 0, -.13))
  }

  let firstFrame = true
  function update(pose, delta, time, animate = true) {
    const alpha = firstFrame || !animate ? 1 : 1 - Math.exp(-8 * delta)
    firstFrame = false
    const breath = animate ? Math.sin(time*1.9) : 0
    const target = poses[pose] ?? poses.rest
    const calm = ['rest','recover','stretch','meals'].includes(pose)
    const blink = animate ? Math.max(0, 1 - Math.abs(time % 4.3 - 3.2)*10) : 0
    const openness = calm ? 1 : pose === 'tired' || pose === 'sleep' ? .46 : .7
    bones.Hips.position.x = MathUtils.lerp(bones.Hips.position.x, pose === 'knee' ? .087 : 0, alpha)
    for (const name of ['Spine','Spine1','Spine2','Neck','Head','RightUpLeg','RightLeg','RightFoot','LeftUpLeg']) {
      let [x=0,y=0,z=0] = target[name] ?? []
      if (name === 'Spine2') x += breath * (pose === 'abdomen' ? .04 : .016)
      if (name === 'Spine1' && pose === 'stretch') x -= .065 * breath
      if (name === 'Head' && animate) {
        x += pose === 'tired' || pose === 'sleep' ? .09*Math.sin(time*1.65) : .018*breath
        y += calm ? .12*Math.sin(time*.84) : 0
      }
      bones[name].quaternion.slerp(new Quaternion().setFromEuler(new Euler(x,y,z)), alpha)
    }
    // 低头时让马尾保持下垂，跟随头部转动略微滞后。
    if (bones.Ponytail) {
      const headAngle = new Euler().setFromQuaternion(localRotation(bones.Head))
      const sway = animate ? Math.sin(time*2.2)*.035 : 0
      const tilt = new Euler(-headAngle.x*.72+sway, 0, -headAngle.z*.7+sway)
      bones.Ponytail.quaternion.slerp(new Quaternion().setFromEuler(tilt), animate ? 1-Math.exp(-5*delta) : 1)
    }
    // 眼睑、眉梢和嘴角单独蒙皮，眨眼与表情不会改变头部轮廓。
    bones.Smile.position.y = MathUtils.lerp(bones.Smile.position.y, calm ? 0 : -.029, alpha)
    for (const side of sides) {
      const eye = bones[side+'Eye'], brow = bones[side+'Brow']
      const lid = pose === 'sleep' && side === 'Right' ? .13 : openness
      eye.scale.y = MathUtils.lerp(eye.scale.y, lid*(1 - blink*.94), Math.min(1, alpha*4))
      brow.rotation.z = MathUtils.lerp(brow.rotation.z, calm ? 0 : (side === 'Left' ? -.28 : .28), alpha)
      reach(side, armGoal(side, pose, breath, animate ? time : 0), alpha)
    }
    model.updateWorldMatrix(true, true)
  }
  return {bones, update, point}
}

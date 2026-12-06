import {MathUtils,Quaternion,Euler,Vector3} from 'three'

const poses={
 rest:{Spine2:{x:-.025},Head:{x:-.035}},
 recover:{Spine2:{x:-.06},Head:{x:-.06}},
 tired:{Spine:{x:.24},Spine1:{x:.2},Spine2:{x:.1},Neck:{x:.12},Head:{x:.3,z:.07}},
 head:{Spine1:{x:.06,z:.06},Spine2:{z:.04},Neck:{z:.09},Head:{x:.12,z:.18}},
 abdomen:{Spine:{x:.28},Spine1:{x:.23},Spine2:{x:.12},Head:{x:.2}},
 knee:{Spine:{x:.5},Spine1:{x:.3,z:.09},Spine2:{x:.12},Head:{x:.15},RightUpLeg:{x:1},RightLeg:{x:-1.2}},
 stress:{Spine:{x:.13},Spine1:{x:.16},Spine2:{x:.1},Neck:{x:.12},Head:{x:.25}}
}

// Every frame starts from the imported bind pose. The mesh and its skeleton
// stay together; no previous offset is subtracted from a freshly reset bone.
export function createHealthAvatarRig(model,space){
 const bones={},base=new Map(),rotations=new Map(),hands=new Map()
 model.traverse(node=>{if(node.isBone){bones[node.name]=node;base.set(node.name,{position:node.position.clone(),quaternion:node.quaternion.clone(),scale:node.scale.clone()})}})
 const point=(name,offset=new Vector3())=>{
  const bone=bones[name],position=space.worldToLocal(bone.getWorldPosition(new Vector3()))
  return position.add(offset)
 }
 const rotateToward=(joint,child,target)=>{
  const origin=joint.getWorldPosition(new Vector3())
  const direction=child.getWorldPosition(new Vector3()).sub(origin).normalize()
  const desired=target.clone().sub(origin).normalize()
  const rotation=new Quaternion().setFromUnitVectors(direction,desired).multiply(joint.getWorldQuaternion(new Quaternion()))
  joint.quaternion.copy(joint.parent.getWorldQuaternion(new Quaternion()).invert().multiply(rotation)).normalize()
  joint.updateWorldMatrix(false,true)
 }
 function reach(side,target,hint){
  const upper=bones[side+'Arm'],lower=bones[side+'ForeArm'],hand=bones[side+'Hand']
  const root=upper.getWorldPosition(new Vector3()),elbow=lower.getWorldPosition(new Vector3()),wrist=hand.getWorldPosition(new Vector3())
  const a=root.distanceTo(elbow),b=elbow.distanceTo(wrist),destination=space.localToWorld(target.clone())
  const direction=destination.clone().sub(root),distance=MathUtils.clamp(direction.length(),Math.abs(a-b)+.001,a+b-.001)
  direction.normalize()
  const bend=space.localToWorld(hint.clone()).sub(root);bend.addScaledVector(direction,-bend.dot(direction)).normalize()
  const along=(a*a+distance*distance-b*b)/(2*distance),height=Math.sqrt(Math.max(0,a*a-along*along))
  const desiredElbow=root.clone().addScaledVector(direction,along).addScaledVector(bend,height)
  rotateToward(upper,lower,desiredElbow)
  rotateToward(lower,hand,root.clone().addScaledVector(direction,distance))
 }
 function armGoals(pose){
  const hip=point('Hips'),head=point('Head'),stomach=point('Spine1'),knee=point('RightLeg')
  const goals={
   Left:{target:new Vector3(.29,hip.y-.1,.025),hint:new Vector3(.55,1.12,-.08)},
   Right:{target:new Vector3(-.29,hip.y-.1,.025),hint:new Vector3(-.55,1.12,-.08)}
  }
  if(pose==='tired'){
   goals.Left.target.set(.27,hip.y-.1,.14);goals.Right.target.set(-.27,hip.y-.1,.14)
  }
  if(pose==='head'||pose==='stress'){
   goals.Right={target:head.clone().add(new Vector3(-.16,.09,.1)),hint:head.clone().add(new Vector3(-.5,-.17,.18))}
  }
  if(pose==='stress')goals.Left={target:head.clone().add(new Vector3(.16,.09,.1)),hint:head.clone().add(new Vector3(.5,-.17,.18))}
  if(pose==='abdomen'){
   goals.Left={target:stomach.clone().add(new Vector3(.035,-.055,.19)),hint:stomach.clone().add(new Vector3(.37,-.24,.17))}
   goals.Right={target:stomach.clone().add(new Vector3(-.04,-.13,.18)),hint:stomach.clone().add(new Vector3(-.37,-.27,.17))}
  }
  if(pose==='knee'){
   goals.Right={target:knee.clone().add(new Vector3(-.015,.1,.105)),hint:knee.clone().add(new Vector3(-.3,.27,.22))}
   goals.Left.target=hip.clone().add(new Vector3(.23,.07,.22));goals.Left.hint.set(.5,hip.y+.14,.18)
  }
  return goals
 }
 function update(pose,delta,time,animate=true){
  for(const [name,bone] of Object.entries(bones)){const original=base.get(name);bone.position.copy(original.position);bone.quaternion.copy(original.quaternion);bone.scale.copy(original.scale)}
  const wanted=poses[pose]||poses.rest
  for(const [name,bone] of Object.entries(bones)){
   const target=wanted[name]||{},current=rotations.get(name)||{x:0,y:0,z:0}
   for(const axis of ['x','y','z'])current[axis]=MathUtils.damp(current[axis],target[axis]||0,7,delta)
   rotations.set(name,current)
   let motion=animate&&name==='Spine2'?Math.sin(time*2)*.013:0
   if(animate&&pose==='tired'&&name==='Head')motion+=(1+Math.sin(time*1.3))*.045
   if(animate&&pose==='abdomen'&&name==='Spine2')motion+=Math.sin(time*1.7)*.035
   if(animate&&pose==='stress'&&name==='Head')motion+=Math.sin(time*2.1)*.035
   bone.quaternion.multiply(new Quaternion().setFromEuler(new Euler(current.x+motion,current.y,current.z)))
  }
  model.updateWorldMatrix(true,true)
  const goals=armGoals(pose)
  for(const side of ['Left','Right']){
   let current=hands.get(side)
   if(!current){current={target:point(side+'Hand'),hint:goals[side].hint.clone()};hands.set(side,current)}
   const alpha=1-Math.exp(-7*delta)
   current.target.lerp(goals[side].target,alpha);current.hint.lerp(goals[side].hint,alpha)
   reach(side,current.target,current.hint)
  }
  model.updateWorldMatrix(true,true)
 }
 return{bones,update,point}
}

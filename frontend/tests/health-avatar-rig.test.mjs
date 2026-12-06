import test from 'node:test'
import assert from 'node:assert/strict'
import {readFile} from 'node:fs/promises'
import {Bone,Group,Object3D,Vector3} from 'three'
import {createHealthAvatarRig} from '../src/health-avatar-rig.mjs'

// Read the production GLB's actual joint hierarchy and bind transforms. No
// renderer or texture decoder is needed to measure skeletal motion.
async function fixture(){
 const bytes=await readFile(new URL('../public/models/campus-health-avatar.glb',import.meta.url))
 const gltf=JSON.parse(bytes.subarray(20,20+bytes.readUInt32LE(12)).toString())
 const joints=new Set(gltf.skins.flatMap(skin=>skin.joints))
 const nodes=gltf.nodes.map((node,index)=>{
  const object=joints.has(index)?new Bone():new Object3D();object.name=node.name
  if(node.translation)object.position.fromArray(node.translation)
  if(node.rotation)object.quaternion.fromArray(node.rotation)
  if(node.scale)object.scale.fromArray(node.scale)
  return object
 })
 gltf.nodes.forEach((node,index)=>node.children?.forEach(child=>nodes[index].add(nodes[child])))
 const model=new Group(),space=new Group();space.add(model)
 gltf.scenes[gltf.scene].nodes.forEach(index=>model.add(nodes[index]))
 const bounds=gltf.accessors[gltf.meshes[0].primitives[0].attributes.POSITION],scale=1.88/(bounds.max[1]-bounds.min[1])
 model.scale.setScalar(scale);model.position.y=-bounds.min[1]*scale
 const rig=createHealthAvatarRig(model,space);let time=0
 function settle(pose,seconds=2){for(let i=0;i<seconds*60;i++)rig.update(pose,1/60,time+=1/60,false)}
 settle('rest')
 return{rig,settle,point:name=>rig.point(name).clone()}
}

test('fatigue stays visibly bowed across many animation frames',async()=>{
 const {rig,settle,point}=await fixture(),head=point('Head'),upright=rig.bones.Head.quaternion.clone()
 settle('tired');const bowed=point('Head'),rotation=rig.bones.Head.quaternion.clone()
 assert.ok(bowed.z>head.z+.2,'fatigue must bend the torso forward')
 assert.ok(rotation.angleTo(upright)>.3,'fatigue must lower the head')
 settle('tired',20)
 assert.ok(point('Head').distanceTo(bowed)<.001,'holding a state must not cancel it or accumulate rotation')
})

test('head discomfort raises a real hand to the temple',async()=>{
 const {settle,point}=await fixture(),neutral=point('RightHand')
 settle('head')
 assert.ok(point('RightHand').y>neutral.y+.6)
 assert.ok(point('RightHand').distanceTo(point('Head'))<.24)
})

test('abdominal discomfort puts both hands over the abdomen',async()=>{
 const {settle,point}=await fixture();settle('abdomen')
 for(const name of ['LeftHand','RightHand'])assert.ok(point(name).distanceTo(point('Spine1'))<.27)
 assert.ok(point('LeftHand').distanceTo(point('RightHand'))<.15)
})

test('knee discomfort bends the leg and brings a hand to the knee',async()=>{
 const {settle,point}=await fixture(),neutral=point('RightLeg');settle('knee')
 assert.ok(point('RightLeg').y>neutral.y+.18)
 assert.ok(point('RightHand').distanceTo(point('RightLeg'))<.19)
})

test('stress raises both hands, and repeated switching returns to neutral',async()=>{
 const {rig,settle,point}=await fixture(),neutral=Object.fromEntries(['Head','LeftHand','RightHand'].map(name=>[name,point(name)]))
 settle('stress')
 for(const name of ['LeftHand','RightHand'])assert.ok(point(name).distanceTo(point('Head'))<.25)
 for(let i=0;i<5;i++)for(const pose of ['head','abdomen','tired','stress','knee','rest'])settle(pose)
 for(const [name,position] of Object.entries(neutral))assert.ok(point(name).distanceTo(position)<.002,`${name} must recover without drift`)
 for(const bone of Object.values(rig.bones))assert.ok(Math.abs(bone.quaternion.length()-1)<.00001)
})

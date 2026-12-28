package daunleak.base.module.impl.render.pets;

import daunleak.base.utils.annotation.IMinecraft;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

@Environment(EnvType.CLIENT)
public class DogBrain implements IMinecraft {
   private Vec3 prevPos;
   private Vec3 pos;
   private Vec3 motion = Vec3.ZERO;
   private Vec3 smoothVel = Vec3.ZERO;
   private float direction = (float)(Math.random() * 360.0);
   private float smoothBody;
   private float smoothHeadYaw;
   private float smoothHeadPitch;
   private boolean lay;
   private long lastMoveTime = System.currentTimeMillis();
   private double leashVelY = 0.0;
   private int attackTargetId = -1;
   public float prevLimbSwingAmount;
   public float limbSwingAmount;
   public float limbSwing;
   private LocalPlayer entity;
   private LivingEntity attackTarget;

   private float prevBiteProgress = 0.0f;
   private float biteProgress = 0.0f;
   private int biteTicks = 0;

   public void setEntity(LocalPlayer entity) {
      this.entity = entity;
   }

   public void reset() {
      this.pos = null;
      this.prevPos = null;
      this.motion = Vec3.ZERO;
      this.smoothVel = Vec3.ZERO;
      this.attackTarget = null;
      this.attackTargetId = -1;
      this.lastMoveTime = System.currentTimeMillis();
      this.lay = false;
      this.limbSwing = 0.0f;
      this.limbSwingAmount = 0.0f;
      this.prevLimbSwingAmount = 0.0f;
      this.smoothBody = 0.0f;
      this.smoothHeadYaw = 0.0f;
      this.smoothHeadPitch = 0.0f;
      this.biteTicks = 0;
      this.biteProgress = 0.0f;
      this.prevBiteProgress = 0.0f;
   }

   public void setAttackTarget(LivingEntity target) {
      if (target == null) {
         this.attackTarget = null;
         this.attackTargetId = -1;
         this.biteTicks = 0;
         this.biteProgress = 0.0f;
         this.prevBiteProgress = 0.0f;
      } else {
         int newId = target.getId();
         if (newId != this.attackTargetId) {
            this.attackTarget = target;
            this.attackTargetId = newId;
            this.biteTicks = 0;
            this.biteProgress = 0.0f;
            this.prevBiteProgress = 0.0f;
         }
      }
   }

   public LivingEntity getAttackTarget() {
      return this.attackTarget;
   }

   public void onUpdate() {
      if (this.entity != null && mc.level != null) {
         Vec3 playerPos = this.entity.position();
         if (this.pos == null) {
            this.pos = playerPos;
            this.prevPos = this.pos;
            this.motion = Vec3.ZERO;
            this.smoothVel = Vec3.ZERO;
         } else {
            this.prevPos = this.pos;
            this.prevBiteProgress = this.biteProgress;
            double distToPlayer = this.pos.distanceTo(playerPos);
            if (distToPlayer > 20.0) {
               float angle = (float)Math.toRadians(this.entity.getYRot() + 140.0F);
               this.pos = new Vec3(playerPos.x + Math.cos(angle) * 1.5, playerPos.y, playerPos.z + Math.sin(angle) * 1.5);
               this.prevPos = this.pos;
               this.motion = Vec3.ZERO;
               this.smoothVel = Vec3.ZERO;
            } else {
               boolean onGround = this.isSolidBox(this.pos.x, this.pos.y - 0.1, this.pos.z, 0.25);
               boolean playerHighAbove = !this.entity.onGround() && playerPos.y - this.pos.y > 1.5;
               if (!onGround && !playerHighAbove) {
                  this.motion = this.motion.add(0.0, -0.078, 0.0);
               } else if (onGround && this.motion.y < 0.0) {
                  this.motion = new Vec3(this.motion.x, 0.0, this.motion.z);
               }

               if (this.attackTarget != null) {
                  boolean dead = !this.attackTarget.isAlive() || this.attackTarget.isRemoved();
                  boolean tooFar = playerPos.distanceTo(this.attackTarget.position()) > 7.0;
                  boolean dogFar = this.pos.distanceTo(this.attackTarget.position()) > 16.0;
                  if (dead || tooFar || dogFar) {
                     this.attackTarget = null;
                     this.attackTargetId = -1;
                     this.biteTicks = 0;
                     this.biteProgress = 0.0f;
                     this.prevBiteProgress = 0.0f;
                  }
               }

               if (this.attackTarget != null) {
                  this.handleAttackMode(onGround);
               } else if (playerHighAbove) {
                  this.biteProgress = 0.0f;
                  this.handleFollowFlying(playerPos);
               } else {
                  this.biteProgress = 0.0f;
                  this.handleFollowPlayer(playerPos, distToPlayer);
               }

               if (!playerHighAbove) {
                  this.motion = new Vec3(this.motion.x * 0.88, this.motion.y, this.motion.z * 0.88);
                  this.pos = this.moveWithCollision(this.pos, this.motion);
               }

               this.handleRotation();
               this.limbTick();
               if (this.motion.horizontalDistanceSqr() > 4.0E-4 || this.attackTarget != null) {
                  this.lastMoveTime = System.currentTimeMillis();
               }

               this.lay = (this.attackTarget == null) && (System.currentTimeMillis() - this.lastMoveTime > 2500L);
            }
         }
      }
   }

   private void handleAttackMode(boolean onGround) {
      Vec3 targetPos = this.attackTarget.position();
      this.biteTicks++;

      float targetYaw = this.attackTarget.getYRot();
      double rad = Math.toRadians(targetYaw);

      double backX = Math.sin(rad);
      double backZ = -Math.cos(rad);

      double distToTarget = this.pos.distanceTo(targetPos);

      double targetDistBehind;
      if (distToTarget > 2.2) {

         targetDistBehind = 0.85;
         this.biteProgress = Math.max(0.0f, this.biteProgress - 0.25f);
      } else {

         float biteCycle = Mth.sin(this.biteTicks * 0.45F);
         this.biteProgress = Math.max(0.0f, biteCycle);

         targetDistBehind = 0.7 - biteCycle * 0.35;
      }

      Vec3 behindAnchor = new Vec3(
         targetPos.x + backX * targetDistBehind,
         targetPos.y,
         targetPos.z + backZ * targetDistBehind
      );

      Vec3 toAnchor = behindAnchor.subtract(this.pos);
      double hDist = Math.sqrt(toAnchor.x * toAnchor.x + toAnchor.z * toAnchor.z);

      if (onGround && (this.biteTicks % 10 == 0) && distToTarget < 2.5) {
         this.motion = new Vec3(this.motion.x, 0.16, this.motion.z);
      }

      double speed;
      if (hDist > 3.0) {
         speed = 0.48;
      } else if (hDist > 1.2) {
         speed = 0.40;
      } else if (hDist > 0.4) {
         speed = 0.32;
      } else if (hDist > 0.1) {
         speed = 0.22;
      } else {
         speed = 0.0;
      }

      Vec3 wantedVel;
      if (hDist > 0.04 && speed > 0.0) {
         Vec3 dir = toAnchor.normalize();
         wantedVel = new Vec3(dir.x * speed, 0.0, dir.z * speed);
      } else {
         wantedVel = Vec3.ZERO;
      }

      this.smoothVel = lerpVec(this.smoothVel, wantedVel, 0.28);
      this.motion = new Vec3(this.smoothVel.x, this.motion.y, this.smoothVel.z);
   }

   private void handleFollowPlayer(Vec3 playerPos, double distToPlayer) {
      Vec3 wantedVel;
      if (distToPlayer > 2.5) {
         double speed = distToPlayer > 7.0 ? 0.46 : 0.34;
         Vec3 dir = playerPos.subtract(this.pos).normalize();
         wantedVel = new Vec3(dir.x * speed, 0.0, dir.z * speed);
      } else if (distToPlayer < 0.6) {
         double xM = -Math.sin(Math.toRadians(this.direction)) * 0.04;
         double zM = Math.cos(Math.toRadians(this.direction)) * 0.04;
         wantedVel = new Vec3(xM, 0.0, zM);
      } else {
         wantedVel = Vec3.ZERO;
         this.direction += 0.5F;
      }

      this.smoothVel = lerpVec(this.smoothVel, wantedVel, 0.16);
      this.motion = new Vec3(this.smoothVel.x, this.motion.y, this.smoothVel.z);
   }

   private void handleFollowFlying(Vec3 playerPos) {
      Vec3 playerMotion = this.entity.getDeltaMovement();
      Vec3 behindOffset = playerMotion.horizontalDistance() > 0.02 ? playerMotion.normalize().scale(-1.2) : Vec3.ZERO;
      Vec3 anchor = new Vec3(playerPos.x + behindOffset.x, playerPos.y - 1.6, playerPos.z + behindOffset.z);
      double dist = this.pos.distanceTo(anchor);
      if (dist > 6.0) {
         this.pos = lerpVec(this.pos, anchor, 0.6);
         this.leashVelY = 0.0;
         this.motion = Vec3.ZERO;
         this.smoothVel = Vec3.ZERO;
      } else {
         double hDist = Math.sqrt(
            (this.pos.x - anchor.x) * (this.pos.x - anchor.x)
               + (this.pos.z - anchor.z) * (this.pos.z - anchor.z)
         );
         double tH = hDist < 1.5 ? 0.06 : Mth.clamp(hDist * 0.045, 0.06, 0.18);
         double nx = this.pos.x + (anchor.x - this.pos.x) * tH;
         double nz = this.pos.z + (anchor.z - this.pos.z) * tH;
         double dy = anchor.y - this.pos.y;
         this.leashVelY -= 0.018;
         this.leashVelY += dy * 0.055;
         this.leashVelY *= 0.8;
         double ny = this.pos.y + this.leashVelY;
         this.pos = new Vec3(nx, ny, nz);
         this.motion = Vec3.ZERO;
         this.smoothVel = Vec3.ZERO;
      }
   }

   private static Vec3 lerpVec(Vec3 from, Vec3 to, double t) {
      return new Vec3(
         from.x + (to.x - from.x) * t,
         from.y + (to.y - from.y) * t,
         from.z + (to.z - from.z) * t
      );
   }

   private void handleRotation() {
      if (this.attackTarget != null) {
         Vec3 targetPos = this.attackTarget.position();
         Vec3 toTarget = targetPos.subtract(this.pos);
         if (toTarget.horizontalDistance() > 0.01) {
            float targetBody = (float)Math.toDegrees(Math.atan2(-toTarget.x, toTarget.z));
            this.smoothBody = this.smoothBody + wrapDegrees(targetBody - this.smoothBody) * 0.4F;
         }
      } else if (this.motion.x != 0.0 || this.motion.z != 0.0) {
         float targetBody = (float)Math.toDegrees(Math.atan2(-this.motion.x, this.motion.z));
         this.smoothBody = this.smoothBody + wrapDegrees(targetBody - this.smoothBody) * 0.15F;
      }

      Vec3 lookAt;
      if (this.attackTarget != null) {
         lookAt = this.attackTarget.position().add(0.0, 0.4, 0.0);
      } else if (mc.options != null && mc.options.getCameraType().isFirstPerson()) {
         lookAt = mc.player != null ? mc.player.getEyePosition() : mc.gameRenderer.mainCamera().position();
      } else {
         lookAt = mc.gameRenderer.mainCamera().position();
      }

      Vec3 headPos = this.pos.add(0.0, 0.55, 0.0);
      double dx = lookAt.x - headPos.x;
      double dy = lookAt.y - headPos.y;
      double dz = lookAt.z - headPos.z;
      float worldYaw = (float)Math.toDegrees(Math.atan2(-dx, dz));
      float targetHeadPitch = (float)(-Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz))));
      float targetHeadYaw = wrapDegrees(this.smoothBody - worldYaw);
      float yawLimit = this.lay ? 90.0F : 70.0F;
      targetHeadYaw = Mth.clamp(targetHeadYaw, -yawLimit, yawLimit);
      targetHeadPitch = Mth.clamp(targetHeadPitch, -30.0F, 30.0F);
      this.smoothHeadYaw = this.smoothHeadYaw + (targetHeadYaw - this.smoothHeadYaw) * 0.25F;
      this.smoothHeadPitch = this.smoothHeadPitch + (targetHeadPitch - this.smoothHeadPitch) * 0.25F;
   }

   private void limbTick() {
      this.prevLimbSwingAmount = this.limbSwingAmount;
      float f = (float)this.motion.horizontalDistance() * 4.0F;
      if (f > 1.0F) {
         f = 1.0F;
      }

      this.limbSwingAmount = this.limbSwingAmount + (f - this.limbSwingAmount) * 0.3F;
      this.limbSwing = this.limbSwing + this.limbSwingAmount;
   }

   private Vec3 moveWithCollision(Vec3 current, Vec3 vel) {
      double W = 0.3;
      double H = 0.5;
      double nx = current.x;
      double ny = current.y;
      double nz = current.z;
      double newY = ny + vel.y;
      if (vel.y < 0.0) {
         double groundY = this.findGroundBelow(nx, ny, nz, 0.5);
         if (groundY != -999.0 && newY < groundY) {
            newY = groundY;
            this.motion = new Vec3(this.motion.x, 0.0, this.motion.z);
         }
      }

      ny = newY;
      double newX = nx + vel.x;
      if (this.isSolidBox(newX, ny + 0.01, nz, 0.3)) {
         double stepY = ny + 1.01;
         if (!this.isSolidBox(newX, stepY + 0.01, nz, 0.3) && !this.isSolidBox(newX, stepY + 0.5 - 0.01, nz, 0.3)) {
            this.motion = new Vec3(this.motion.x, Math.max(this.motion.y, 0.18), this.motion.z);
         } else {
            newX = nx;
            this.motion = new Vec3(0.0, this.motion.y, this.motion.z);
         }
      }

      nx = newX;
      double newZ = nz + vel.z;
      if (this.isSolidBox(nx, ny + 0.01, newZ, 0.3)) {
         double stepY = ny + 1.01;
         if (!this.isSolidBox(nx, stepY + 0.01, newZ, 0.3) && !this.isSolidBox(nx, stepY + 0.5 - 0.01, newZ, 0.3)) {
            this.motion = new Vec3(this.motion.x, Math.max(this.motion.y, 0.18), this.motion.z);
         } else {
            newZ = nz;
            this.motion = new Vec3(this.motion.x, this.motion.y, 0.0);
         }
      }

      nz = newZ;
      double groundSnap = this.findGroundBelow(nx, ny + 0.3, nz, 0.5);
      if (groundSnap != -999.0 && ny < groundSnap) {
         ny += Math.min(groundSnap - ny, 0.15);
         if (this.motion.y < 0.0) {
            this.motion = new Vec3(this.motion.x, 0.0, this.motion.z);
         }
      }

      return new Vec3(nx, ny, nz);
   }

   private double findGroundBelow(double x, double y, double z, double height) {
      if (mc.level == null) {
         return -999.0;
      }

      for (double dy = 0.0; dy <= 4.0; dy += 0.5) {
         double checkY = y - dy;
         BlockPos bp = BlockPos.containing(x, checkY - 0.1, z);
         if (!mc.level.getBlockState(bp).getCollisionShape(mc.level, bp).isEmpty()) {
            return bp.getY() + 1.0;
         }
      }

      return -999.0;
   }

   private boolean isSolidBox(double x, double y, double z, double w) {
      if (mc.level == null) {
         return false;
      }

      double[] offsets = new double[]{-w, w};

      for (double dx : offsets) {
         for (double dz : offsets) {
            BlockPos bp = BlockPos.containing(x + dx, y, z + dz);
            if (!mc.level.getBlockState(bp).getCollisionShape(mc.level, bp).isEmpty()) {
               return true;
            }
         }
      }

      return false;
   }

   private static float wrapDegrees(float deg) {
      deg %= 360.0F;
      if (deg >= 180.0F) {
         deg -= 360.0F;
      }

      if (deg < -180.0F) {
         deg += 360.0F;
      }

      return deg;
   }

   public Vec3 getPos(float tickDelta) {
      if (this.prevPos != null && this.pos != null) {
         return new Vec3(
            Mth.lerp(tickDelta, this.prevPos.x, this.pos.x),
            Mth.lerp(tickDelta, this.prevPos.y, this.pos.y),
            Mth.lerp(tickDelta, this.prevPos.z, this.pos.z)
         );
      } else {
         return this.pos != null ? this.pos : Vec3.ZERO;
      }
   }

   public Vec3 getPos() {
      return this.pos != null ? this.pos : Vec3.ZERO;
   }

   public float getBody() {
      return this.smoothBody;
   }

   public float getYaw() {
      return this.smoothHeadYaw;
   }

   public float getPitch() {
      return this.smoothHeadPitch;
   }

   public boolean isLay() {
      return this.lay;
   }

   public float getBiteProgress(float tickDelta) {
      return Mth.lerp(tickDelta, this.prevBiteProgress, this.biteProgress);
   }
}
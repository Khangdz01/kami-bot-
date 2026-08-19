package com.kami.baritone.modules;

import com.kami.baritone.Categories;
import com.kami.baritone.bridge.BaritoneDriver;
import com.kami.baritone.core.KamiContext;
import com.kami.baritone.core.KamiCoordinator;
import com.kami.baritone.core.KamiTask;
import com.kami.baritone.core.MiningRegion;
import com.kami.baritone.core.MiningSession;
import com.kami.baritone.core.MiningStrategy;
import com.kami.baritone.core.MiningToolPattern;
import com.kami.baritone.core.MiningTraversal;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import meteordevelopment.meteorclient.events.world.TickEvent.Pre;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.settings.BlockListSetting.Builder;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.FindItemResult;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.meteorclient.utils.player.Rotations;
import meteordevelopment.meteorclient.utils.world.BlockUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.entity.FallingBlockEntity;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public final class KamiMining extends Module {
   private static final int n = 256;
   private static final int qb = 1200;
   private static final int l = 20;
   private static final int cb = 3;
   private static final double v = 20.25;
   private static final int zb = 40;
   private static final int x = 3;
   private static final int o = 16;
   private static final int h = 40;
   private static final int jb = 6;
   private static final double lc = 0.04;
   private final SettingGroup bc = this.settings.getDefaultGroup();
   private final SettingGroup xb = this.settings.createGroup("Area");
   private final Setting<List<Block>> i = this.bc
      .add(
         ((Builder)((Builder)new Builder().name("target-blocks")).description("Blocks used by the selected mining strategy."))
            .defaultValue(new Block[]{Blocks.STONE})
            .build()
      );
   private final Setting<MiningStrategy> ub = this.bc
      .add(
         ((meteordevelopment.meteorclient.settings.EnumSetting.Builder)((meteordevelopment.meteorclient.settings.EnumSetting.Builder)((meteordevelopment.meteorclient.settings.EnumSetting.Builder)new meteordevelopment.meteorclient.settings.EnumSetting.Builder()
                     .name("strategy"))
                  .description("Free uses Baritone block mining. Area stays inside the imported selection."))
               .defaultValue(MiningStrategy.FREE))
            .build()
      );
   private final Setting<Boolean> d = this.bc
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                     .name("pause"))
                  .description("Pause or resume the current mining session."))
               .defaultValue(false))
            .build()
      );
   private final Setting<MiningTraversal> ob = this.xb
      .add(
         ((meteordevelopment.meteorclient.settings.EnumSetting.Builder)((meteordevelopment.meteorclient.settings.EnumSetting.Builder)((meteordevelopment.meteorclient.settings.EnumSetting.Builder)((meteordevelopment.meteorclient.settings.EnumSetting.Builder)new meteordevelopment.meteorclient.settings.EnumSetting.Builder()
                        .name("traversal"))
                     .description("Order used to scan targets inside the imported selection."))
                  .defaultValue(MiningTraversal.ZIG_ZAG))
               .visible(() -> this.ub.get() == MiningStrategy.AREA))
            .build()
      );
   private final Setting<MiningToolPattern> mb = this.xb
      .add(
         ((meteordevelopment.meteorclient.settings.EnumSetting.Builder)((meteordevelopment.meteorclient.settings.EnumSetting.Builder)((meteordevelopment.meteorclient.settings.EnumSetting.Builder)((meteordevelopment.meteorclient.settings.EnumSetting.Builder)new meteordevelopment.meteorclient.settings.EnumSetting.Builder()
                        .name("tool-pattern"))
                     .description("One-by-one mining or a server tool that breaks one vertical 3x3 face per center block."))
                  .defaultValue(MiningToolPattern.ONE_BY_ONE))
               .visible(() -> this.ub.get() == MiningStrategy.AREA))
            .build()
      );
   private final Setting<Integer> vb = this.xb
      .add(
         ((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)((meteordevelopment.meteorclient.settings.IntSetting.Builder)new meteordevelopment.meteorclient.settings.IntSetting.Builder()
                        .name("settle-ticks"))
                     .description("Ticks to wait after a successful 3x3 center break. Lower values mine rows faster; zero is the most aggressive."))
                  .defaultValue(2))
               .range(0, 10)
               .sliderRange(0, 10)
               .visible(() -> this.ub.get() == MiningStrategy.AREA && this.mb.get() == MiningToolPattern.THREE_BY_THREE))
            .build()
      );
   private final Setting<Boolean> kb = this.xb
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                        .name("continuous-row"))
                     .description("Follow the ordered center goals and let Baritone mine while moving along the row."))
                  .defaultValue(false))
               .visible(() -> this.ub.get() == MiningStrategy.AREA && this.mb.get() == MiningToolPattern.THREE_BY_THREE))
            .build()
      );
   private final Setting<Boolean> m = this.xb
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                        .name("sprint-continuous-row"))
                     .description("Allow Baritone to sprint while following the ordered center goals in Continuous Row mode."))
                  .defaultValue(false))
               .visible(() -> this.ub.get() == MiningStrategy.AREA && this.mb.get() == MiningToolPattern.THREE_BY_THREE && (Boolean)this.kb.get()))
            .build()
      );
   private final Setting<Boolean> tc = this.xb
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                        .name("place-support-blocks"))
                     .description("Let Continuous Row place blocks to bridge holes and climb back onto the exact row axis."))
                  .defaultValue(true))
               .visible(() -> this.ub.get() == MiningStrategy.AREA && this.mb.get() == MiningToolPattern.THREE_BY_THREE && (Boolean)this.kb.get()))
            .build()
      );
   private final Setting<List<Block>> hc = this.xb
      .add(
         ((Builder)((Builder)((Builder)new Builder().name("support-blocks")).description("Blocks Kami and Baritone may place for Continuous Row support."))
               .defaultValue(new Block[]{Blocks.COBBLESTONE, Blocks.DIRT, Blocks.NETHERRACK})
               .visible(
                  () -> this.ub.get() == MiningStrategy.AREA
                     && this.mb.get() == MiningToolPattern.THREE_BY_THREE
                     && (Boolean)this.kb.get()
                     && (Boolean)this.tc.get()
               ))
            .build()
      );
   private final Setting<Boolean> w = this.xb
      .add(
         ((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)((meteordevelopment.meteorclient.settings.BoolSetting.Builder)new meteordevelopment.meteorclient.settings.BoolSetting.Builder()
                        .name("clear-obstacles"))
                     .description("Use a hotbar pickaxe to clear a direct obstacle inside the selected region."))
                  .defaultValue(true))
               .visible(() -> this.ub.get() == MiningStrategy.AREA && this.mb.get() == MiningToolPattern.ONE_BY_ONE))
            .build()
      );
   private final KamiCoordinator gc;
   private final ArrayDeque<BlockPos> dc = new ArrayDeque<>();
   private final List<BlockPos> f = new ArrayList<>();
   private final ArrayDeque<BlockPos> ac = new ArrayDeque<>();
   private final ArrayDeque<BlockPos> s = new ArrayDeque<>();
   private boolean nb;
   private boolean pc;
   private boolean e;
   private long q;
   private int k;
   private int db;
   private int hb;
   private boolean gb;
   private boolean j;
   private BlockPos fc;
   private int ec = -1;
   private boolean r;
   private BlockPos kc;
   private KamiMining.FaceMiningState wb = KamiMining.FaceMiningState.PREPARE;
   private int sb;
   private int yb;
   private int fb;
   private int ib;
   private int rb;
   private int t;
   private int qc;
   private int tb;
   private int eb;
   private boolean oc;
   private boolean cc;
   private boolean z;
   private boolean lb;
   private boolean uc;
   private BlockPos c;
   private BlockPos ic;
   private BlockPos pb;
   private BlockPos nc;
   private Vec3d ab;
   private BlockState rc;
   private int u;
   private int bb;
   private BlockPos y;
   private BlockState[] jc;
   private boolean b;
   private int p;
   private boolean g;
   private MiningSession.Status sc = MiningSession.Status.IDLE;

   public KamiMining(KamiCoordinator coordinator) {
      super(Categories.KAMI_BARITONE, "kami-mining", "Kami Baritone mining orchestration.");
      this.gc = coordinator;
   }

   public void onActivate() {
      this.nb = true;
      this.pc = false;
      this.d.set(false);
      this.sc = MiningSession.Status.IDLE;
      this.e();
   }

   public void onDeactivate() {
      this.fb();
      this.gc.cancelMining();
      this.nb = false;
      this.d.set(false);
      this.e();
      this.b(MiningSession.Status.IDLE, false);
   }

   @EventHandler
   private void b(Pre event) {
      if (this.mc.player != null && this.mc.world != null && this.mc.interactionManager != null) {
         if (!(Boolean)this.kb.get() || !(Boolean)this.tc.get()) {
            this.gc.getNavigationService().d();
         }

         if (this.nb) {
            this.nb = false;
            this.db();
            if (!this.isActive()) {
               return;
            }
         }

         MiningSession.Status status = this.gc.getStatus();
         if (this.gc.getCurrentTask() != KamiTask.LOOT && this.gc.getCurrentTask() != KamiTask.SELL) {
            if (this.b) {
               this.s();
            }

            if ((Boolean)this.d.get() && status == MiningSession.Status.RUNNING) {
               if (this.gc.pauseMining()) {
                  this.gc.getNavigationService().c();
                  this.gc.getNavigationService().d();
                  this.b(MiningSession.Status.PAUSED, true);
               }
            } else if (!(Boolean)this.d.get() && status == MiningSession.Status.PAUSED) {
               if (this.gc.resumeMining()) {
                  this.b(MiningSession.Status.RUNNING, true);
               }
            } else if (this.gc.getStatus() == MiningSession.Status.RUNNING) {
               if (this.ub.get() == MiningStrategy.AREA) {
                  this.eb();
               }
            }
         } else {
            if (!this.b) {
               this.r();
            }
         }
      } else {
         this.gc.getNavigationService().c();
         this.gc.getNavigationService().d();
         this.fb();
         if (this.gc.getStatus() != MiningSession.Status.IDLE) {
            this.gc.cancelMining();
         }
      }
   }

   public String getInfoString() {
      MiningSession session = this.b();
      if (session == null) {
         return this.gc.getStatus().name().toLowerCase();
      } else if (this.mb.get() == MiningToolPattern.THREE_BY_THREE && session.getRegion() != null) {
         return session.getStatus().name().toLowerCase()
            + " 3x3 band "
            + (this.sb + 1)
            + " lane "
            + (this.yb + 1)
            + " depth "
            + (this.fb + 1)
            + " "
            + this.wb.name().toLowerCase();
      } else if (session.getCurrentTarget() != null) {
         return session.getStatus().name().toLowerCase() + " " + session.getCurrentTarget().toShortString();
      } else {
         return session.getRegion() != null
            ? session.getStatus().name().toLowerCase() + " scan " + session.getScannedBlocks() + "/" + session.getRegion().volume()
            : session.getStatus().name().toLowerCase();
      }
   }

   private void db() {
      if (this.ub.get() == MiningStrategy.FREE && ((List)this.i.get()).isEmpty()) {
         this.b("No target blocks configured.");
      } else if (!this.gc.getNavigationService().k().d()) {
         if (!this.pc) {
            this.b("Baritone path manager is unavailable.");
            this.pc = true;
         }
      } else if (this.ub.get() == MiningStrategy.FREE) {
         if (!this.gc.startMining((Block)((List)this.i.get()).get(0))) {
            this.b("Could not start free mining with " + this.gc.getNavigationService().g() + ".");
         } else {
            this.b(MiningSession.Status.RUNNING, true);
            this.info("Strategy: free; target: %s", new Object[]{((Block)((List)this.i.get()).get(0)).getName().getString()});
         }
      } else {
         Optional<BaritoneDriver.SelectionBounds> selection = this.gc.getNavigationService().j();
         if (selection.isEmpty()) {
            this.b("No valid Baritone Selection found.");
         } else {
            BaritoneDriver.SelectionBounds bounds = selection.get();
            MiningRegion region = new MiningRegion(bounds.d(), bounds.c());
            if (!this.gc.startAreaSession((List<Block>)this.i.get(), region, (MiningTraversal)this.ob.get())) {
               this.b("Could not create Area mining session.");
            } else {
               if (this.mb.get() == MiningToolPattern.THREE_BY_THREE) {
                  if (this.ob.get() != MiningTraversal.ZIG_ZAG) {
                     this.b("3x3 currently requires Zig-Zag traversal.");
                     return;
                  }

                  this.c(region, bounds.e());
               } else {
                  this.b(region);
               }

               this.b(MiningSession.Status.RUNNING, true);
               this.info(
                  "Strategy: area; region: %s; traversal: %s; tool: %s; targets: %s",
                  new Object[]{
                     region.describe(),
                     ((MiningTraversal)this.ob.get()).name().toLowerCase(),
                     ((MiningToolPattern)this.mb.get()).name().toLowerCase(),
                     ((List)this.i.get()).isEmpty() ? "all breakable blocks" : Integer.toString(((List)this.i.get()).size())
                  }
               );
            }
         }
      }
   }

   private void eb() {
      MiningSession session = this.b();
      if (session != null && session.getRegion() != null) {
         if (this.mb.get() == MiningToolPattern.THREE_BY_THREE) {
            this.d(session);
         } else {
            BlockPos current = session.getCurrentTarget();
            if (current != null) {
               if (session.getRegion().contains(current) && this.p(current)) {
                  this.k++;
                  if (this.k > 1200) {
                     this.warning("Target timed out inside region: %s", new Object[]{current.toShortString()});
                     this.b(session, "target timeout");
                  } else if (this.fc != null) {
                     this.b(session, current);
                  } else if (!(this.mc.player.squaredDistanceTo(current.toCenterPos()) > 20.25)) {
                     this.gc.getNavigationService().h();
                     this.gb = false;
                     this.db = 0;
                     this.hb = 0;
                     BlockUtils.breakBlock(current, true);
                  } else if (!this.gb) {
                     this.kc = this.b(session.getRegion(), current);
                     if (this.gc.navigateTo(this.kc)) {
                        this.gb = true;
                        this.db = 0;
                     } else {
                        this.hb++;
                        if (this.hb >= 3 && !this.k(current)) {
                           this.b(session, "navigation start failed");
                        }
                     }
                  } else if (this.gc.getNavigationService().e()) {
                     this.db = 0;
                  } else {
                     this.db++;
                     if (this.db >= 20) {
                        this.db = 0;
                        this.gb = false;
                        this.kc = null;
                        this.hb++;
                        if (this.hb >= 3 && !this.k(current)) {
                           this.b(session, "navigation stopped before reaching target");
                        }
                     }
                  }
               } else {
                  this.fb();
                  session.setCurrentTarget(null);
                  this.k = 0;
               }
            } else {
               this.u();
               BlockPos next = this.w();
               if (next != null) {
                  this.k = 0;
                  this.db = 0;
                  this.hb = 0;
                  this.gb = false;
                  this.b().setCurrentTarget(next);
               } else {
                  if (this.e && this.dc.isEmpty()) {
                     if (!this.j) {
                        if (this.b().getTargetBlocks().isEmpty()) {
                           this.info("No breakable blocks remain inside the selected region.", new Object[0]);
                        } else {
                           this.warning("No target blocks found inside the selected region.", new Object[0]);
                        }

                        this.j = true;
                     }

                     this.gc.completeMining();
                     this.b(MiningSession.Status.COMPLETED, true);
                  }
               }
            }
         }
      } else {
         this.b("Area session has no MiningRegion.");
      }
   }

   private void u() {
      MiningSession session = this.b();
      MiningRegion region = session.getRegion();
      int scanned = 0;

      while (!this.e && scanned < 256) {
         BlockPos pos = this.b(region, this.q++);
         this.e = this.q >= region.volume();
         scanned++;
         session.addScannedBlocks(1L);
         if (this.p(pos)) {
            this.dc.addLast(pos);
         }
      }
   }

   private BlockPos b(MiningRegion region, long index) {
      long xLength = (long)region.getMax().getX() - region.getMin().getX() + 1L;
      long zLength = (long)region.getMax().getZ() - region.getMin().getZ() + 1L;
      long layerSize = xLength * zLength;
      long yIndex = index / layerSize;
      long rowIndex = index % layerSize;
      long zIndex = rowIndex / xLength;
      long xIndex = rowIndex % xLength;
      if (this.b().getTraversal() == MiningTraversal.ZIG_ZAG) {
         if ((yIndex & 1L) == 1L) {
            zIndex = zLength - 1L - zIndex;
         }

         if ((yIndex + zIndex & 1L) == 1L) {
            xIndex = xLength - 1L - xIndex;
         }
      }

      return new BlockPos(
         Math.toIntExact(region.getMin().getX() + xIndex),
         Math.toIntExact(region.getMin().getY() + yIndex),
         Math.toIntExact(region.getMin().getZ() + zIndex)
      );
   }

   private BlockPos w() {
      if (this.dc.isEmpty()) {
         return null;
      } else if (this.b().getTraversal() != MiningTraversal.ZIG_ZAG && this.b().getTraversal() != MiningTraversal.LAYER_BY_LAYER) {
         BlockPos nearest = null;
         double nearestDistance = Double.MAX_VALUE;

         for (BlockPos candidate : this.dc) {
            double distance = this.mc.player.squaredDistanceTo(candidate.toCenterPos());
            if (distance < nearestDistance) {
               nearest = candidate;
               nearestDistance = distance;
            }
         }

         this.dc.remove(nearest);
         return nearest;
      } else {
         return this.dc.removeFirst();
      }
   }

   private boolean p(BlockPos pos) {
      MiningSession session = this.b();
      if (session == null) {
         return false;
      } else {
         BlockState state = this.mc.world.getBlockState(pos);
         return !session.getTargetBlocks().isEmpty()
            ? session.getTargetBlocks().contains(state.getBlock())
            : !state.isAir() && state.getFluidState().isEmpty() && BlockUtils.canBreak(pos, state);
      }
   }

   private BlockPos b(MiningRegion region, BlockPos target) {
      BlockPos best = target;
      double bestDistance = this.mc.player.squaredDistanceTo(target.toCenterPos());

      for (BlockPos candidate : new BlockPos[]{
         target.north(), target.south(), target.east(), target.west(), target.up(), target.down()
      }) {
         if (this.mc.world.getBlockState(candidate).isAir() && (region.contains(candidate) || this.b(target, region))) {
            double distance = this.mc.player.squaredDistanceTo(candidate.toCenterPos());
            if (distance < bestDistance) {
               best = candidate;
               bestDistance = distance;
            }
         }
      }

      return best;
   }

   private boolean b(BlockPos pos, MiningRegion region) {
      return pos.getX() == region.getMin().getX()
         || pos.getX() == region.getMax().getX()
         || pos.getY() == region.getMin().getY()
         || pos.getY() == region.getMax().getY()
         || pos.getZ() == region.getMin().getZ()
         || pos.getZ() == region.getMax().getZ();
   }

   private void b(MiningRegion region) {
      this.q = 0L;
      this.e = false;
      this.dc.clear();
      this.j = false;
   }

   private void c(MiningRegion region, BlockPos selectionPos2) {
      this.wb = KamiMining.FaceMiningState.PREPARE;
      this.sb = 0;
      this.yb = 0;
      this.fb = 0;
      this.oc = selectionPos2.getX() == region.getMax().getX();
      this.cc = selectionPos2.getZ() == region.getMin().getZ();
      this.f.clear();
      this.i();
   }

   private void d(MiningSession session) {
      MiningRegion region = session.getRegion();
      switch (this.wb) {
         case PREPARE:
            this.b(session, region);
            break;
         case MOVE_TRANSITION:
            this.m();
            break;
         case TURN_ROTATE:
            this.h(session);
            break;
         case TURN_BREAK:
            this.c(session);
            break;
         case TURN_SETTLE:
            this.f(session);
            break;
         case MOVE_TO_FACE:
            this.j(session);
            break;
         case ROTATE:
            this.t();
            break;
         case BREAK_FACE:
            this.b(session);
            break;
         case WAIT_SETTLE:
            this.e(session);
            break;
         case COMPLETE:
            this.gc.getNavigationService().d();
            this.gc.completeMining();
            this.b(MiningSession.Status.COMPLETED, true);
      }
   }

   private void b(MiningSession session, MiningRegion region) {
      int xLength = region.getMax().getX() - region.getMin().getX() + 1;
      int laneCount = (xLength + 2) / 3;
      int yLength = region.getMax().getY() - region.getMin().getY() + 1;
      int bandCount = (yLength + 2) / 3;
      int depthCount = region.getMax().getZ() - region.getMin().getZ() + 1;
      if (this.sb >= bandCount) {
         this.wb = KamiMining.FaceMiningState.COMPLETE;
      } else {
         if (this.f.isEmpty()) {
            this.f(region, depthCount);
         }

         if (this.fb >= this.f.size()) {
            this.b("3x3 planner produced an invalid row target index.");
         } else {
            this.c = this.f.get(this.fb);
            if (this.fb == 0 && this.pb != null) {
               this.ic = this.pb;
               this.pb = null;
            } else {
               this.ic = this.f(this.c);
            }

            session.setCurrentTarget(this.c);
            this.i();
            if (this.fb >= depthCount || this.yb >= laneCount) {
               this.b("3x3 planner produced an invalid face index.");
            } else if (!this.p(this.c)) {
               this.k(session);
            } else {
               this.wb = KamiMining.FaceMiningState.MOVE_TO_FACE;
            }
         }
      }
   }

   private void j(MiningSession session) {
      if (!this.p(this.c)) {
         if ((Boolean)this.kb.get() && this.c(this.c)) {
            this.gc.getNavigationService().h();
            this.z = false;
            this.bb = 6;
            this.ab();
         } else {
            this.k(session);
         }
      } else if ((Boolean)this.kb.get()) {
         this.i(session);
      } else {
         if (this.z) {
            this.gc.getNavigationService().h();
            this.v();
         }

         if (this.n(this.ic)) {
            this.gc.getNavigationService().h();
            this.gb = false;
            this.db = 0;
            this.hb = 0;
            this.wb = KamiMining.FaceMiningState.ROTATE;
         } else if (!this.gb) {
            if (this.gc.navigateTo(this.ic)) {
               this.gb = true;
               this.db = 0;
            } else if (++this.hb >= 3) {
               this.b("Could not reach the required 3x3 face approach at " + this.ic.toShortString() + ".");
            }
         } else if (this.gc.getNavigationService().e()) {
            this.db = 0;
         } else {
            if (++this.db >= 20) {
               this.db = 0;
               this.gb = false;
               if (++this.hb >= 3) {
                  this.b("Path stopped before the required 3x3 face approach at " + this.ic.toShortString() + ".");
               }
            }
         }
      }
   }

   private void i(MiningSession session) {
      if (this.z) {
         this.z();
      }

      if (this.nc == null) {
         this.nc = this.d();
      }

      if (this.g(this.nc)) {
         this.gc.getNavigationService().h();
         this.v();
         this.k(session);
      } else if (this.bb > 0) {
         this.bb--;
      } else {
         if (this.z) {
            if (this.gc.getNavigationService().e()) {
               this.tb = 0;
               if (!this.bb()) {
                  this.gc.getNavigationService().h();
                  this.z = false;
                  this.bb = 6;
                  this.ab();
               }

               return;
            }

            if (++this.tb < 20) {
               return;
            }

            this.tb = 0;
            this.z = false;
            if (++this.eb >= 3) {
               this.b("Continuous 3x3 row path stopped before goal " + this.nc.toShortString() + ".");
               return;
            }
         }

         this.gc.getNavigationService().h();
         this.x();
         if (!this.o(this.nc)) {
            this.b(this.nc);
            this.z();
            if (!this.gc.navigateToExact(this.nc)) {
               if (++this.eb >= 3) {
                  this.b("Could not start continuous 3x3 row goal " + this.nc.toShortString() + ".");
               }
            } else {
               session.setCurrentTarget(this.c);
               this.z = true;
               this.tb = 0;
               this.ab();
            }
         }
      }
   }

   private BlockPos d() {
      return this.c;
   }

   private void m() {
      BlockPos waypoint = this.ac.peekFirst();
      if (waypoint == null) {
         if (!this.s.isEmpty()) {
            this.jb();
         } else {
            this.wb = KamiMining.FaceMiningState.PREPARE;
         }
      } else {
         boolean reachedWaypoint = this.kb.get() ? this.g(waypoint) : this.n(waypoint);
         if (reachedWaypoint) {
            this.gc.getNavigationService().h();
            this.ac.removeFirst();
            this.x();
            if (this.ac.isEmpty()) {
               if (!this.s.isEmpty()) {
                  this.jb();
               } else {
                  this.wb = KamiMining.FaceMiningState.PREPARE;
               }
            }
         } else if (!this.gb) {
            if ((Boolean)this.kb.get()) {
               if (this.o(waypoint)) {
                  return;
               }

               this.b(waypoint);
            }

            boolean pathStarted = this.kb.get() ? this.gc.navigateToExact(waypoint) : this.gc.navigateTo(waypoint);
            if (pathStarted) {
               this.gb = true;
               this.db = 0;
            } else if (++this.hb >= 3) {
               this.b("Could not follow the required 3x3 row transition through " + waypoint.toShortString() + ".");
            }
         } else if (this.gc.getNavigationService().e()) {
            this.db = 0;
         } else {
            if (++this.db >= 20) {
               this.db = 0;
               this.gb = false;
               if (++this.hb >= 3) {
                  this.b("Path stopped during the required 3x3 row transition through " + waypoint.toShortString() + ".");
               }
            }
         }
      }
   }

   private void jb() {
      this.c = this.s.peekFirst();
      if (this.c == null) {
         this.gb();
      } else {
         this.i();
         if (!this.p(this.c)) {
            this.s.removeFirst();
            this.jb();
         } else {
            this.wb = KamiMining.FaceMiningState.TURN_ROTATE;
         }
      }
   }

   private void h(MiningSession session) {
      if (!this.p(this.c)) {
         this.ib();
      } else if (this.lb) {
         this.lb = false;
         this.uc = false;
         this.jc = this.e(this.c);
         this.ib = 0;
         session.setCurrentTarget(this.c);
         this.wb = KamiMining.FaceMiningState.TURN_BREAK;
      } else {
         if (!this.uc) {
            this.uc = true;
            this.b(this.c, (Runnable)(() -> this.lb = true));
         }
      }
   }

   private void c(MiningSession session) {
      if (!this.b(this.c, this.jc) && this.p(this.c)) {
         if (++this.ib > 40) {
            if (++this.t >= 3) {
               this.b("3x3 row connector did not update at " + this.c.toShortString() + ".");
               return;
            }

            this.jc = this.e(this.c);
            this.ib = 0;
         }

         this.l(this.c);
         this.b(this.c, (Runnable) null);
         BlockUtils.breakBlock(this.c, true);
         session.setCurrentTarget(this.c);
      } else {
         this.rb = (Integer)this.vb.get();
         this.wb = KamiMining.FaceMiningState.TURN_SETTLE;
      }
   }

   private void f(MiningSession session) {
      if (this.rb-- <= 0) {
         if (this.p(this.c)) {
            if (++this.qc > 16) {
               this.b("3x3 row connector kept refilling at " + this.c.toShortString() + ".");
            } else {
               this.jc = this.e(this.c);
               this.ib = 0;
               this.t = 0;
               this.wb = KamiMining.FaceMiningState.TURN_BREAK;
            }
         } else {
            this.ib();
         }
      }
   }

   private void ib() {
      if (!this.s.isEmpty()) {
         this.s.removeFirst();
      }

      this.c = null;
      this.jc = null;
      if (!this.s.isEmpty()) {
         this.jb();
      } else {
         this.gb();
      }
   }

   private void gb() {
      this.i();
      if (this.y != null) {
         this.ac.addLast(this.y);
         this.y = null;
         this.wb = KamiMining.FaceMiningState.MOVE_TRANSITION;
      } else {
         this.wb = KamiMining.FaceMiningState.PREPARE;
      }
   }

   private void t() {
      if (!this.p(this.c)) {
         this.wb = KamiMining.FaceMiningState.PREPARE;
      } else if (this.lb) {
         this.lb = false;
         this.uc = false;
         this.jc = this.d(this.c);
         this.ib = 0;
         this.wb = KamiMining.FaceMiningState.BREAK_FACE;
      } else {
         if (!this.uc) {
            this.uc = true;
            this.b(this.c, (Runnable)(() -> this.lb = true));
         }
      }
   }

   private void b(MiningSession session) {
      if (!this.c(this.c, this.jc) && this.p(this.c)) {
         if (++this.ib > 40) {
            if (++this.t >= 3) {
               this.b("3x3 face did not update at " + this.c.toShortString() + ".");
               return;
            }

            this.jc = this.d(this.c);
            this.ib = 0;
         }

         this.l(this.c);
         this.b(this.c, (Runnable) null);
         BlockUtils.breakBlock(this.c, true);
         session.setCurrentTarget(this.c);
      } else {
         this.rb = (Integer)this.vb.get();
         this.wb = KamiMining.FaceMiningState.WAIT_SETTLE;
      }
   }

   private void e(MiningSession session) {
      if (this.rb-- <= 0) {
         if (this.p(this.c)) {
            if (++this.qc > 16) {
               this.b("3x3 face kept refilling after gravity settled at " + this.c.toShortString() + ".");
            } else {
               this.jc = this.d(this.c);
               this.ib = 0;
               this.t = 0;
               this.wb = KamiMining.FaceMiningState.BREAK_FACE;
            }
         } else if (!(Boolean)this.kb.get() || this.nc == null || this.g(this.nc)) {
            this.k(session);
         } else if (!this.j(this.nc)) {
            if (!this.o(this.nc)) {
               if (this.b(this.nc)) {
                  this.gc.getNavigationService().h();
                  this.z = this.gc.navigateToExact(this.nc);
                  this.tb = 0;
                  if (!this.z && ++this.eb >= 3) {
                     this.g(session);
                  }
               } else {
                  this.g(session);
               }
            }
         } else if (this.gc.getNavigationService().e()) {
            this.tb = 0;
         } else if (++this.tb >= 20) {
            this.tb = 0;
            this.z = false;
            if (++this.eb >= 3) {
               this.b("Continuous 3x3 row step stopped before reaching " + this.nc.toShortString() + ".");
            } else {
               if (this.gc.navigateToExact(this.nc)) {
                  this.z = true;
               }
            }
         }
      }
   }

   private void g(MiningSession session) {
      MiningRegion region = session.getRegion();
      int depthCount = region.getMax().getZ() - region.getMin().getZ() + 1;
      this.warning("No configured support block can bridge %s; asking Baritone to find a fallback route.", new Object[]{this.nc.toShortString()});
      this.gc.getNavigationService().h();
      this.gc.getNavigationService().d();
      this.v();
      boolean hasNextCenter = this.fb + 1 < depthCount;
      BlockPos nextCenter = hasNextCenter ? this.f.get(this.fb + 1) : null;
      this.k(session);
      if (nextCenter != null) {
         this.b(nextCenter, "continuous row hole");
         this.wb = KamiMining.FaceMiningState.MOVE_TRANSITION;
      }
   }

   private void k(MiningSession session) {
      MiningRegion region = session.getRegion();
      int depthCount = region.getMax().getZ() - region.getMin().getZ() + 1;
      int xLength = region.getMax().getX() - region.getMin().getX() + 1;
      int laneCount = (xLength + 2) / 3;
      int yLength = region.getMax().getY() - region.getMin().getY() + 1;
      int bandCount = (yLength + 2) / 3;
      boolean completedLane = this.fb + 1 >= depthCount;
      boolean completedBand = completedLane && this.yb + 1 >= laneCount;
      boolean completedLaneForward = this.cb();
      BlockPos completedFaceCenter = this.c;
      if (this.z) {
         this.gc.getNavigationService().h();
      }

      if ((Boolean)this.kb.get()) {
         this.v();
      }

      this.fb++;
      if (this.fb >= depthCount) {
         this.fb = 0;
         this.yb++;
         this.f.clear();
         if (this.yb >= laneCount) {
            this.yb = 0;
            this.sb++;
            this.oc = completedFaceCenter.getX() > region.getMin().getX() + (xLength - 1) / 2;
            this.cc = completedFaceCenter.getZ() == region.getMin().getZ();
         }
      }

      this.ac.clear();
      this.s.clear();
      this.y = null;
      if (completedLane && !completedBand) {
         int feetY = completedFaceCenter.getY() - 1;
         int transitionZ = completedFaceCenter.getZ() + (completedLaneForward ? 1 : -1);
         BlockPos transitionWaypoint = new BlockPos(completedFaceCenter.getX(), feetY, transitionZ);
         BlockPos nextRowCenter = new BlockPos(
            this.b(region, this.yb), completedFaceCenter.getY(), this.cb() ? region.getMin().getZ() : region.getMax().getZ()
         );
         if ((Boolean)this.kb.get()) {
            BlockPos crossLaneWaypoint = new BlockPos(nextRowCenter.getX(), feetY, transitionZ);
            BlockPos nextRowApproach = this.f(nextRowCenter);
            if (this.i(transitionWaypoint) && this.i(crossLaneWaypoint) && this.i(nextRowApproach)) {
               this.ac.addLast(transitionWaypoint);
               this.ac.addLast(crossLaneWaypoint);
               this.ac.addLast(nextRowApproach);
            } else {
               this.b(nextRowCenter, "continuous U-turn");
            }
         } else if (this.i(transitionWaypoint)) {
            int nextLaneMinX = this.c(region, this.yb);
            int nextLaneMaxX = this.e(region, this.yb);
            this.ac.addLast(transitionWaypoint);

            for (int x = nextLaneMinX; x <= nextLaneMaxX; x++) {
               this.s.addLast(new BlockPos(x, completedFaceCenter.getY(), transitionZ));
            }

            this.y = new BlockPos(nextRowCenter.getX(), feetY, transitionZ);
         } else {
            this.b(nextRowCenter, "row transition");
         }
      } else if (completedBand && this.sb < bandCount) {
         int nextCenterY = this.d(region, this.sb);
         int nextStartZ = this.cc ? region.getMin().getZ() : region.getMax().getZ();
         BlockPos nextBandStart = new BlockPos(this.b(region, 0), nextCenterY, nextStartZ);
         BlockPos preferredApproach = this.f(nextBandStart);
         if (this.i(preferredApproach)) {
            this.ac.addLast(preferredApproach);
         } else {
            this.b(nextBandStart, "band transition");
         }
      }

      session.setCurrentTarget(null);
      this.c = null;
      this.ic = null;
      this.jc = null;
      this.i();
      if (!completedLane && !this.f.isEmpty()) {
         this.c = this.f.get(this.fb);
         this.ic = this.f(this.c);
         session.setCurrentTarget(this.c);
         this.wb = this.p(this.c) ? KamiMining.FaceMiningState.MOVE_TO_FACE : KamiMining.FaceMiningState.PREPARE;
      } else {
         this.wb = this.ac.isEmpty() ? KamiMining.FaceMiningState.PREPARE : KamiMining.FaceMiningState.MOVE_TRANSITION;
      }
   }

   private boolean cb() {
      return (this.yb & 1) == 0 ? this.cc : !this.cc;
   }

   private void f(MiningRegion region, int depthCount) {
      boolean forward = this.cb();
      int centerX = this.b(region, this.yb);
      int centerY = this.d(region, this.sb);

      for (int depth = 0; depth < depthCount; depth++) {
         int centerZ = forward ? region.getMin().getZ() + depth : region.getMax().getZ() - depth;
         this.f.add(new BlockPos(centerX, centerY, centerZ));
      }
   }

   private int d(MiningRegion region, int band) {
      int bandMaxY = region.getMax().getY() - band * 3;
      int remainingHeight = bandMaxY - region.getMin().getY() + 1;
      return bandMaxY - (remainingHeight >= 3 ? 1 : 0);
   }

   private BlockPos f(BlockPos center) {
      return this.b(center, center.getZ() + (this.cb() ? -2 : 2));
   }

   private BlockPos b(BlockPos rowCenter, int z) {
      return new BlockPos(rowCenter.getX(), rowCenter.getY() - 1, z);
   }

   private void b(BlockPos nextCenter, String transitionName) {
      BlockPos preferred = this.f(nextCenter);
      BlockPos safeGoal = this.c(nextCenter, preferred);
      if (safeGoal == null) {
         this.warning(
            "No safe standing position found near %s; Baritone will try the preferred %s goal.", new Object[]{nextCenter.toShortString(), transitionName}
         );
         safeGoal = preferred;
      } else {
         this.warning("Hole detected during %s; asking Baritone to recover through %s.", new Object[]{transitionName, safeGoal.toShortString()});
      }

      this.ac.addLast(safeGoal);
      this.pb = safeGoal;
   }

   private BlockPos c(BlockPos center, BlockPos preferred) {
      BlockPos best = null;
      int bestScore = Integer.MAX_VALUE;

      for (int yOffset = -2; yOffset <= 2; yOffset++) {
         for (int xOffset = -4; xOffset <= 4; xOffset++) {
            for (int zOffset = -4; zOffset <= 4; zOffset++) {
               BlockPos candidate = preferred.add(xOffset, yOffset, zOffset);
               if (this.m(candidate) && this.b(center, candidate)) {
                  int score = Math.abs(xOffset) + Math.abs(zOffset) + Math.abs(yOffset) * 3;
                  if (score < bestScore) {
                     best = candidate;
                     bestScore = score;
                  }
               }
            }
         }
      }

      return best;
   }

   private boolean m(BlockPos feet) {
      return this.mc.world.getBlockState(feet).isAir() && this.mc.world.getBlockState(feet.up()).isAir() ? this.j(feet) : false;
   }

   private boolean j(BlockPos feet) {
      BlockPos floor = feet.down();
      BlockState floorState = this.mc.world.getBlockState(floor);
      return floorState.getFluidState().isEmpty() && floorState.isSolidBlock(this.mc.world, floor);
   }

   private boolean o(BlockPos feet) {
      if (feet == null || this.j(feet) || !(Boolean)this.tc.get()) {
         this.p = 0;
         return false;
      } else if (this.p > 0) {
         this.p--;
         return true;
      } else {
         FindItemResult support = this.hb();
         if (!support.found()) {
            return false;
         } else {
            BlockPos floor = feet.down();
            if (this.mc.player.squaredDistanceTo(floor.toCenterPos()) > 20.25 || !BlockUtils.canPlace(floor, true)) {
               return false;
            } else if (!BlockUtils.place(floor, support, true, 100, true, true)) {
               return false;
            } else {
               this.p = 2;
               return true;
            }
         }
      }
   }

   private boolean b(BlockPos feet) {
      if (feet != null && !this.j(feet) && (Boolean)this.tc.get()) {
         FindItemResult support = this.hb();
         if (!support.found()) {
            if (!this.g) {
               this.warning("Continuous Row needs a support block in the hotbar to bridge or climb onto %s.", new Object[]{feet.toShortString()});
               this.g = true;
            }

            this.gc.getNavigationService().d();
            return false;
         } else {
            this.g = false;
            return this.gc.getNavigationService().b((List<Block>)this.hc.get());
         }
      } else {
         return false;
      }
   }

   private FindItemResult hb() {
      return InvUtils.findInHotbar(
         stack -> stack.getItem() instanceof BlockItem blockItem ? ((List)this.hc.get()).contains(blockItem.getBlock()) : false
      );
   }

   private boolean i(BlockPos feet) {
      BlockPos floor = feet.down();
      BlockState floorState = this.mc.world.getBlockState(floor);
      boolean supported = floorState.getFluidState().isEmpty() && floorState.isSolidBlock(this.mc.world, floor);
      boolean canBuildSupport = (Boolean)this.tc.get() && floorState.getFluidState().isEmpty() && floorState.isReplaceable() && this.hb().found();
      if (!supported && !canBuildSupport) {
         return false;
      } else {
         BlockState feetState = this.mc.world.getBlockState(feet);
         BlockState headState = this.mc.world.getBlockState(feet.up());
         return (feetState.isAir() || BlockUtils.canBreak(feet)) && (headState.isAir() || BlockUtils.canBreak(feet.up()));
      }
   }

   private boolean b(BlockPos center, BlockPos feet) {
      double eyeX = feet.getX() + 0.5;
      double eyeY = feet.getY() + this.mc.player.getStandingEyeHeight();
      double eyeZ = feet.getZ() + 0.5;
      return center.toCenterPos().squaredDistanceTo(eyeX, eyeY, eyeZ) <= 20.25;
   }

   private boolean h(BlockPos center) {
      if (this.mc.player.squaredDistanceTo(center.toCenterPos()) > 20.25) {
         return false;
      } else {
         BlockHitResult hit = this.mc
            .world
            .raycast(
               new RaycastContext(this.mc.player.getEyePos(), center.toCenterPos(), ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player)
            );
         return hit.getType() == Type.BLOCK && hit.getBlockPos().equals(center);
      }
   }

   private void v() {
      this.gc.getNavigationService().c();
      this.z = false;
      this.nc = null;
      this.tb = 0;
      this.eb = 0;
      this.bb = 0;
      this.ab();
      this.p = 0;
   }

   private void z() {
      if ((Boolean)this.m.get()) {
         this.gc.getNavigationService().i();
      } else {
         this.gc.getNavigationService().c();
      }
   }

   private void b(BlockPos center, Runnable callback) {
      double yaw = Rotations.getYaw(center);
      double pitch = Rotations.getPitch(center);
      this.mc.player.setYaw((float)yaw);
      this.mc.player.setPitch((float)pitch);
      this.mc.player.setHeadYaw((float)yaw);
      Rotations.rotate(yaw, pitch, 100, callback);
   }

   private void l(BlockPos center) {
      int slot = InvUtils.findFastestTool(this.mc.world.getBlockState(center)).slot();
      if (slot >= 0 && slot != this.mc.player.getInventory().selectedSlot) {
         InvUtils.swap(slot, false);
      }
   }

   private int b(MiningRegion region, int lane) {
      int laneMinX = this.c(region, lane);
      int laneMaxX = this.e(region, lane);
      int width = laneMaxX - laneMinX + 1;
      return this.oc ? laneMaxX - (width >= 3 ? 1 : 0) : laneMinX + (width >= 3 ? 1 : 0);
   }

   private int c(MiningRegion region, int lane) {
      return this.oc ? Math.max(region.getMin().getX(), region.getMax().getX() - lane * 3 - 2) : region.getMin().getX() + lane * 3;
   }

   private int e(MiningRegion region, int lane) {
      return this.oc ? region.getMax().getX() - lane * 3 : Math.min(region.getMax().getX(), region.getMin().getX() + lane * 3 + 2);
   }

   private boolean n(BlockPos goal) {
      BlockPos playerPos = this.mc.player.getBlockPos();
      return Math.abs(playerPos.getX() - goal.getX()) <= 1
         && Math.abs(playerPos.getY() - goal.getY()) <= 1
         && Math.abs(playerPos.getZ() - goal.getZ()) <= 1;
   }

   private boolean g(BlockPos goal) {
      return goal != null && this.mc.player.getBlockPos().equals(goal);
   }

   private boolean bb() {
      Vec3d currentPosition = this.c();
      BlockState currentCenterState = this.mc.world.getBlockState(this.c);
      boolean moved = this.ab == null || currentPosition.squaredDistanceTo(this.ab) >= 0.04;
      boolean centerUpdated = this.rc == null || !currentCenterState.equals(this.rc);
      if (!moved && !centerUpdated) {
         return ++this.u < 40;
      } else {
         this.ab = currentPosition;
         this.rc = currentCenterState;
         this.u = 0;
         return true;
      }
   }

   private boolean c(BlockPos center) {
      Box gravityColumn = new Box(
         center.getX() - 1,
         center.getY() - 1,
         center.getZ() - 1,
         center.getX() + 2,
         center.getY() + 8,
         center.getZ() + 2
      );
      return !this.mc.world.getEntitiesByClass(FallingBlockEntity.class, gravityColumn, entity -> true).isEmpty();
   }

   private void ab() {
      this.ab = this.mc.player == null ? null : this.c();
      this.rc = this.mc.world != null && this.c != null ? this.mc.world.getBlockState(this.c) : null;
      this.u = 0;
   }

   private Vec3d c() {
      return new Vec3d(this.mc.player.getX(), this.mc.player.getY(), this.mc.player.getZ());
   }

   private BlockState[] d(BlockPos center) {
      BlockState[] snapshot = new BlockState[9];
      int index = 0;

      for (int y = center.getY() - 1; y <= center.getY() + 1; y++) {
         for (int x = center.getX() - 1; x <= center.getX() + 1; x++) {
            snapshot[index++] = this.mc.world.getBlockState(new BlockPos(x, y, center.getZ()));
         }
      }

      return snapshot;
   }

   private BlockState[] e(BlockPos center) {
      BlockState[] snapshot = new BlockState[9];
      int index = 0;

      for (int y = center.getY() - 1; y <= center.getY() + 1; y++) {
         for (int z = center.getZ() - 1; z <= center.getZ() + 1; z++) {
            snapshot[index++] = this.mc.world.getBlockState(new BlockPos(center.getX(), y, z));
         }
      }

      return snapshot;
   }

   private boolean c(BlockPos center, BlockState[] snapshot) {
      if (snapshot == null) {
         return false;
      } else {
         int index = 0;

         for (int y = center.getY() - 1; y <= center.getY() + 1; y++) {
            for (int x = center.getX() - 1; x <= center.getX() + 1; x++) {
               if (!this.mc.world.getBlockState(new BlockPos(x, y, center.getZ())).equals(snapshot[index++])) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   private boolean b(BlockPos center, BlockState[] snapshot) {
      if (snapshot == null) {
         return false;
      } else {
         int index = 0;

         for (int y = center.getY() - 1; y <= center.getY() + 1; y++) {
            for (int z = center.getZ() - 1; z <= center.getZ() + 1; z++) {
               if (!this.mc.world.getBlockState(new BlockPos(center.getX(), y, z)).equals(snapshot[index++])) {
                  return true;
               }
            }
         }

         return false;
      }
   }

   private void i() {
      this.ib = 0;
      this.rb = 0;
      this.t = 0;
      this.qc = 0;
      this.lb = false;
      this.uc = false;
      this.x();
   }

   private void x() {
      this.gb = false;
      this.kc = null;
      this.db = 0;
      this.hb = 0;
   }

   private MiningSession b() {
      KamiContext context = this.gc.getContext();
      return context.getMiningSession();
   }

   private void r() {
      this.b = true;
      this.fb();
      this.n();
      this.x();
      this.lb = false;
      this.uc = false;
   }

   private void s() {
      this.b = false;
      this.x();
      this.z = false;
      this.tb = this.nc == null ? 0 : 19;
      this.eb = 0;
      this.lb = false;
      this.uc = false;
   }

   private void n() {
      this.gc.getNavigationService().c();
      this.gc.getNavigationService().d();
      this.z = false;
      this.tb = 0;
      this.eb = 0;
   }

   private void e() {
      this.gc.getNavigationService().d();
      this.dc.clear();
      this.e = false;
      this.q = 0L;
      this.k = 0;
      this.db = 0;
      this.hb = 0;
      this.gb = false;
      this.j = false;
      this.wb = KamiMining.FaceMiningState.PREPARE;
      this.sb = 0;
      this.yb = 0;
      this.fb = 0;
      this.oc = false;
      this.cc = true;
      this.v();
      this.c = null;
      this.ic = null;
      this.pb = null;
      this.jc = null;
      this.f.clear();
      this.ac.clear();
      this.s.clear();
      this.y = null;
      this.b = false;
      this.p = 0;
      this.g = false;
      this.i();
      this.fb();
   }

   private void b(MiningSession session, String reason) {
      this.warning("Skipping target %s: %s", new Object[]{session.getCurrentTarget().toShortString(), reason});
      this.fb();
      this.gc.getNavigationService().h();
      session.setCurrentTarget(null);
      this.k = 0;
      this.db = 0;
      this.hb = 0;
      this.gb = false;
   }

   private void b(String message) {
      this.error(message, new Object[0]);
      this.fb();
      this.gc.cancelMining();
      this.e();
   }

   private boolean k(BlockPos target) {
      if ((Boolean)this.w.get() && this.fc == null && this.mc.player != null && this.mc.world != null) {
         MiningSession session = this.b();
         if (session != null && session.getRegion() != null) {
            BlockHitResult hit = this.mc
               .world
               .raycast(
                  new RaycastContext(
                     this.mc.player.getEyePos(), target.toCenterPos(), ShapeType.OUTLINE, FluidHandling.NONE, this.mc.player
                  )
               );
            if (hit.getType() != Type.BLOCK) {
               return false;
            } else {
               BlockPos blocked = hit.getBlockPos();
               if (!blocked.equals(target) && session.getRegion().contains(blocked) && !this.p(blocked) && BlockUtils.canBreak(blocked)) {
                  int pickaxeSlot = this.b(this.mc.world.getBlockState(blocked));
                  if (pickaxeSlot < 0) {
                     this.warning("Obstacle %s blocks target, but no pickaxe is available in the hotbar.", new Object[]{blocked.toShortString()});
                     return false;
                  } else {
                     this.ec = this.mc.player.getInventory().selectedSlot;
                     InvUtils.swap(pickaxeSlot, false);
                     this.fc = blocked.toImmutable();
                     this.r = true;
                     this.gb = false;
                     this.db = 0;
                     this.hb = 0;
                     this.info("Clearing obstacle %s with pickaxe.", new Object[]{blocked.toShortString()});
                     return true;
                  }
               } else {
                  return false;
               }
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private void b(MiningSession session, BlockPos originalTarget) {
      if (this.fc != null) {
         if (session.getRegion().contains(this.fc) && !this.p(this.fc) && !this.mc.world.getBlockState(this.fc).isAir()) {
            if (this.mc.player.squaredDistanceTo(this.fc.toCenterPos()) > 20.25) {
               if (!this.gb) {
                  if (this.gc.navigateTo(this.fc)) {
                     this.gb = true;
                     this.db = 0;
                     return;
                  }

                  this.hb++;
               } else {
                  if (this.gc.getNavigationService().e()) {
                     this.db = 0;
                     return;
                  }

                  this.db++;
                  if (this.db < 20) {
                     return;
                  }

                  this.db = 0;
                  this.gb = false;
                  this.hb++;
               }

               if (this.hb >= 3) {
                  this.warning("Could not reach obstacle %s; skipping target %s.", new Object[]{this.fc.toShortString(), originalTarget.toShortString()});
                  this.fb();
                  this.b(session, "obstacle unreachable");
               }
            } else {
               this.gc.getNavigationService().h();
               this.gb = false;
               this.db = 0;
               BlockUtils.breakBlock(this.fc, true);
            }
         } else {
            this.fb();
         }
      }
   }

   private int b(BlockState state) {
      int bestSlot = -1;
      float bestSpeed = 1.0F;

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = this.mc.player.getInventory().getStack(slot);
         if (this.b(stack)) {
            float speed = stack.getMiningSpeedMultiplier(state);
            if (speed > bestSpeed) {
               bestSpeed = speed;
               bestSlot = slot;
            }
         }
      }

      return bestSlot;
   }

   private boolean b(ItemStack stack) {
      return stack.isOf(Items.WOODEN_PICKAXE)
         || stack.isOf(Items.STONE_PICKAXE)
         || stack.isOf(Items.IRON_PICKAXE)
         || stack.isOf(Items.GOLDEN_PICKAXE)
         || stack.isOf(Items.DIAMOND_PICKAXE)
         || stack.isOf(Items.NETHERITE_PICKAXE);
   }

   private void fb() {
      this.kb();
      this.fc = null;
      this.ec = -1;
      this.gb = false;
      this.db = 0;
      this.hb = 0;
   }

   private void kb() {
      if (this.r && this.ec >= 0 && this.ec < 9 && this.mc.player != null) {
         InvUtils.swap(this.ec, false);
         this.mc.player.getInventory().selectedSlot = this.ec;
      }

      this.r = false;
   }

   private void b(MiningSession.Status status, boolean chat) {
      if (status != this.sc) {
         this.sc = status;
         if (chat) {
            this.info("Mining status: %s", new Object[]{status.name().toLowerCase()});
         }
      }
   }

   private static enum FaceMiningState {
      PREPARE,
      MOVE_TRANSITION,
      TURN_ROTATE,
      TURN_BREAK,
      TURN_SETTLE,
      MOVE_TO_FACE,
      ROTATE,
      BREAK_FACE,
      WAIT_SETTLE,
      COMPLETE;
   }
}

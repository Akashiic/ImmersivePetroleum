package flaxbeard.immersivepetroleum.common.projector;

import blusunrize.immersiveengineering.ImmersiveEngineering;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import flaxbeard.immersivepetroleum.client.projector.ProjectorClient;
import flaxbeard.immersivepetroleum.common.PetroleumConfig;
import java.util.List;
import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MathHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

public final class ItemProjector extends Item {
   public ItemProjector() {
      this.setMaxStackSize(1);
      this.setUnlocalizedName("immersivepetroleum.projector");
      this.setTextureName("immersivepetroleum:schematic");
      this.setCreativeTab(ImmersiveEngineering.creativeTab);
   }

   public static ProjectorSettings settings(ItemStack item) {
      if (item != null
         && item.getItem() == PetroleumProjectorContent.ITEM_PROJECTOR
         && item.stackSize == 1
         && item.hasTagCompound()
         && item.getTagCompound().hasKey("petroleumProjector", 10)) {
         try {
            return ProjectorSettings.read(item.getTagCompound().getCompoundTag("petroleumProjector"));
         } catch (RuntimeException var2) {
            return null;
         }
      } else {
         return null;
      }
   }

   public static void save(ItemStack item, ProjectorSettings settings) {
      if (!item.hasTagCompound()) {
         item.setTagCompound(new NBTTagCompound());
      }

      item.getTagCompound().setTag("petroleumProjector", settings.write());
   }

   public static void initialize(ItemStack item, World world) {
      if (world != null
         && !world.isRemote
         && item != null
         && item.stackSize == 1
         && item.getItem() == PetroleumProjectorContent.ITEM_PROJECTOR
         && (!item.hasTagCompound() || !item.getTagCompound().hasKey("petroleumProjector"))) {
         UUID token = UUID.randomUUID();
         save(
            item,
            new ProjectorSettings(
               token.getMostSignificantBits(), token.getLeastSignificantBits(), 0, "", 0, false, false, false, world.provider.dimensionId, 0, 0, 0, -1
            )
         );
      }
   }

   public void onUpdate(ItemStack item, World world, Entity entity, int slot, boolean selected) {
      if (!world.isRemote && settings(item) == null) {
         initialize(item, world);
      }
   }

   public ItemStack onItemRightClick(ItemStack item, World world, EntityPlayer player) {
      if (!PetroleumConfig.enableProjector) {
         return item;
      } else {
         initialize(item, world);
         ProjectorSettings s = settings(item);
         if (s != null && s.revision != Integer.MAX_VALUE) {
            if (player.isSneaking()) {
               if (!world.isRemote) {
                  ProjectorSettings next = s.edit(
                     s.multiblock, s.rotation, s.mirrored, false, s.pinned ? s.projection : !s.projection, s.dimension, s.x, s.y, s.z, s.layer
                  );
                  save(item, next);
                  player.inventory.markDirty();
                  ProjectorCreativeBuild.cancel(player);
               }
            } else if (world.isRemote && !s.projection) {
               ProjectorClient.open();
            }

            return item;
         } else {
            return item;
         }
      }
   }

   public boolean onItemUse(ItemStack item, EntityPlayer player, World world, int x, int y, int z, int side, float hx, float hy, float hz) {
      if (PetroleumConfig.enableProjector
         && player != null
         && player.worldObj == world
         && player.getCurrentEquippedItem() == item
         && !(player.getDistanceSq(x + 0.5, y + 0.5, z + 0.5) > 64.0)
         && world.blockExists(x, y, z)
         && player.canPlayerEdit(x, y, z, side, item)) {
         initialize(item, world);
         ProjectorSettings s = settings(item);
         if (s == null || s.revision == Integer.MAX_VALUE) {
            return false;
         } else if (player.isSneaking() && s.pinned) {
            if (!world.isRemote) {
               save(item, s.edit(s.multiblock, s.rotation, s.mirrored, false, s.projection, s.dimension, s.x, s.y, s.z, s.layer));
               player.inventory.markDirty();
               ProjectorCreativeBuild.cancel(player);
            }

            return true;
         } else if (!s.projection) {
            if (world.isRemote) {
               ProjectorClient.open();
            }

            return true;
         } else {
            ProjectorTemplate template = ProjectorCatalog.get(s.multiblock);
            if (template == null || s.pinned) {
               return false;
            } else if (world.isRemote) {
               return true;
            } else {
               int baseY = y;
               if (!world.getBlock(x, y, z).isReplaceable(world, x, y, z) && side == 1) {
                  baseY = y + 1;
               }

               ProjectorTransform transform = new ProjectorTransform(template.sizeX, template.sizeY, template.sizeZ, s.rotation, s.mirrored);
               int facing = horizontal(player);
               int anchorX = transform.alignX(x, facing);
               int anchorZ = transform.alignZ(z, facing);
               if (world.blockExists(x, baseY, z)
                  && baseY + template.sizeY <= world.getHeight()
                  && anchorX >= -30000000
                  && anchorX <= 30000000
                  && anchorZ >= -30000000
                  && anchorZ <= 30000000) {
                  ProjectorSettings next = s.edit(
                     s.multiblock, s.rotation, s.mirrored, true, true, world.provider.dimensionId, anchorX, baseY, anchorZ, s.layer
                  );
                  save(item, next);
                  player.inventory.markDirty();
                  if (player.isSneaking() && player.capabilities.isCreativeMode) {
                     ProjectorCreativeBuild.begin(player, item, next);
                  } else {
                     player.addChatComponentMessage(new ChatComponentTranslation("projector.immersivepetroleum.pinned", new Object[]{anchorX, baseY, anchorZ}));
                  }

                  return true;
               } else {
                  return false;
               }
            }
         }
      } else {
         return false;
      }
   }

   public static int horizontal(EntityPlayer player) {
      int[] directions = new int[]{3, 4, 2, 5};
      return directions[MathHelper.floor_double(player.rotationYaw * 4.0F / 360.0F + 0.5) & 3];
   }

   public boolean apply(EntityPlayerMP player, ProjectorMessage message) {
      if (PetroleumConfig.enableProjector
         && player != null
         && message.isValid()
         && player.inventory.currentItem == message.slot
         && player.openContainer == player.inventoryContainer) {
         ItemStack item = player.getCurrentEquippedItem();
         ProjectorSettings s = settings(item);
         if (s != null && s.tokenHigh == message.tokenHigh && s.tokenLow == message.tokenLow && s.revision == message.revision) {
            String name = s.multiblock;
            int rotation = s.rotation;
            int layer = s.layer;
            boolean mirror = s.mirrored;
            boolean pinned = s.pinned;
            boolean projection = s.projection;
            switch (message.action) {
               case 0:
                  ProjectorTemplate selected = ProjectorCatalog.get(message.multiblock);
                  if (selected == null || message.layer >= selected.sizeY) {
                     return false;
                  }

                  name = message.multiblock;
                  rotation = message.rotation;
                  mirror = message.mirror;
                  layer = message.layer;
                  projection = true;
                  if (!name.equals(s.multiblock)) {
                     pinned = false;
                  }
                  break;
               case 1:
                  rotation = message.rotation;
                  break;
               case 2:
                  mirror = !mirror;
                  break;
               case 3:
                  ProjectorTemplate template = ProjectorCatalog.get(name);
                  if (template == null || message.layer >= template.sizeY) {
                     return false;
                  }

                  layer = message.layer;
                  break;
               case 4:
                  projection = !projection;
                  break;
               case 5:
                  pinned = false;
                  break;
               case 6:
                  return ProjectorCreativeBuild.begin(player, item, s);
               default:
                  return false;
            }

            if (s.revision == Integer.MAX_VALUE) {
               return false;
            } else {
               ProjectorCreativeBuild.cancel(player);
               save(item, s.edit(name, rotation, mirror, pinned, projection, s.dimension, s.x, s.y, s.z, layer));
               player.inventory.markDirty();
               player.inventoryContainer.detectAndSendChanges();
               return true;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   @SideOnly(Side.CLIENT)
   public void addInformation(ItemStack item, EntityPlayer player, List lines, boolean advanced) {
      ProjectorSettings s = settings(item);
      if (s == null) {
         lines.add(StatCollector.translateToLocal("projector.immersivepetroleum.uninitialized"));
      } else {
         lines.add(s.multiblock.isEmpty() ? StatCollector.translateToLocal("projector.immersivepetroleum.select") : s.multiblock);
         lines.add(StatCollector.translateToLocal("projector.immersivepetroleum." + (s.projection ? "projection" : "selection")));
         if (s.pinned) {
            lines.add(s.x + ", " + s.y + ", " + s.z + " / DIM " + s.dimension);
         }

         lines.add(StatCollector.translateToLocal("projector.immersivepetroleum.help"));
      }
   }
}

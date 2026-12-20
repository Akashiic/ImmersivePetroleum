package flaxbeard.immersivepetroleum.common.command;

import flaxbeard.immersivepetroleum.api.reservoir.ReservoirNoiseFieldV1;
import flaxbeard.immersivepetroleum.api.reservoir.ReservoirType;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRecord;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirResolver;
import flaxbeard.immersivepetroleum.common.reservoir.ReservoirRuntime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.command.NumberInvalidException;
import net.minecraft.command.WrongUsageException;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

/**
 * {@code /ip reservoir ...}: the 1.7.10 port of upstream's ReservoirCommand (1.21.1). Operators only.
 * Every sub-command takes an optional {@code <x> <z>} at the end; without it the sender's position is used.
 */
public class CommandImmersivePetroleum extends CommandBase {
   private static final String PREFIX = "chat.immersivepetroleum.command.reservoir.";
   private static final int LOCATE_RADIUS = 1024;

   @Override
   public String getCommandName() {
      return "ip";
   }

   @Override
   public String getCommandUsage(ICommandSender sender) {
      return "chat.immersivepetroleum.command.usage";
   }

   @Override
   public int getRequiredPermissionLevel() {
      return 2;
   }

   @Override
   public void processCommand(ICommandSender sender, String[] args) {
      if (args.length < 2 || !"reservoir".equals(args[0])) {
         throw new WrongUsageException(this.getCommandUsage(sender));
      }
      String action = args[1].toLowerCase(Locale.ROOT);
      if ("locate".equals(action)) {
         this.locate(sender);
      } else if ("get".equals(action)) {
         ReservoirResolver.Result found = this.resolve(sender, args, 2);
         if (found != null) {
            ReservoirRecord record = found.getRecord();
            if (record.isInfinite()) {
               send(sender, "infinite", found.getType().getName());
            } else {
               long capacity = Math.max(1L, record.getCapacity());
               send(sender, "get", record.getAmount(), String.format(Locale.ROOT, "%.1f", record.getAmount() * 100.0 / capacity), found.getType().getName());
            }
         }
      } else if ("set".equals(action) && args.length >= 4) {
         String what = args[2].toLowerCase(Locale.ROOT);
         ReservoirResolver.Result found = this.resolve(sender, args, 4);
         if (found == null) {
            return;
         }
         ReservoirRecord record = found.getRecord();
         if ("amount".equals(what)) {
            long amount = parseLong(sender, args[3], 0L, 4294967295L);
            record.setAmount(amount);
            send(sender, "set.amount.success", record.getAmount());
         } else if ("capacity".equals(what)) {
            long capacity = parseLong(sender, args[3], 0L, 4294967295L);
            record.setCapacity(capacity);
            send(sender, "set.capacity.success", record.getCapacity());
         } else if ("type".equals(what)) {
            ReservoirType type = byName(args[3]);
            if (type == null) {
               send(sender, "set.type.fail", args[3]);
            } else {
               record.setTypeId(type.getId());
               send(sender, "set.type.success", type.getName());
            }
         } else {
            throw new WrongUsageException(this.getCommandUsage(sender));
         }
      } else if ("inf".equals(action) && args.length >= 3) {
         String what = args[2].toLowerCase(Locale.ROOT);
         if ("toggle".equals(what)) {
            ReservoirResolver.Result found = this.resolve(sender, args, 3);
            if (found != null) {
               ReservoirRecord record = found.getRecord();
               record.setInfinite(!record.isInfinite());
               send(sender, "inf.toggle." + (record.isInfinite() ? "set" : "unset"), record.getAnchorX() + " " + record.getAnchorZ());
            }
         } else if ("flow".equals(what) && args.length >= 4) {
            int flow = parseIntBounded(sender, args[3], 1, 10000);
            ReservoirResolver.Result found = this.resolve(sender, args, 4);
            if (found != null) {
               found.getRecord().setInfiniteFlowRate(flow);
               send(sender, "inf.flow", found.getRecord().getInfiniteFlowRate());
            }
         } else {
            throw new WrongUsageException(this.getCommandUsage(sender));
         }
      } else {
         throw new WrongUsageException(this.getCommandUsage(sender));
      }
   }

   private ReservoirResolver.Result resolve(ICommandSender sender, String[] args, int coordIndex) {
      ChunkCoordinates pos = sender.getPlayerCoordinates();
      int x = pos.posX;
      int z = pos.posZ;
      if (args.length >= coordIndex + 2) {
         x = (int)Math.floor(func_110666_a(sender, x, args[coordIndex]));
         z = (int)Math.floor(func_110666_a(sender, z, args[coordIndex + 1]));
      }
      World world = sender.getEntityWorld();
      ReservoirResolver.Result result = ReservoirRuntime.getResolver().resolveOrCreate(world, x, z);
      if (!result.isSuccess()) {
         send(sender, "notfound");
         return null;
      }
      return result;
   }

   private void locate(ICommandSender sender) {
      World world = sender.getEntityWorld();
      if (!(world instanceof WorldServer)) {
         send(sender, "notfound");
         return;
      }
      ChunkCoordinates pos = sender.getPlayerCoordinates();
      ReservoirNoiseFieldV1 field = new ReservoirNoiseFieldV1(world.getSeed());
      // Walk outward ring by ring on a 16-block grid, so the first hit is close to the nearest one.
      for (int ring = 0; ring <= LOCATE_RADIUS / 16; ring++) {
         for (int dx = -ring; dx <= ring; dx++) {
            for (int dz = -ring; dz <= ring; dz++) {
               if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) {
                  continue;
               }
               int x = pos.posX + dx * 16;
               int z = pos.posZ + dz * 16;
               if (field.contains(x, z)) {
                  ReservoirResolver.Result result = ReservoirRuntime.getResolver().resolveOrCreate(world, x, z);
                  if (result.isSuccess()) {
                     send(sender, "locate", result.getType().getName(), x + " " + z);
                     return;
                  }
               }
            }
         }
      }
      send(sender, "notfound");
   }

   private static ReservoirType byName(String text) {
      String wanted = text.toLowerCase(Locale.ROOT);
      for (ReservoirType type : ReservoirRuntime.getRegistry().getTypes()) {
         if (type.getId().equals(wanted) || type.getName().toLowerCase(Locale.ROOT).equals(wanted)) {
            return type;
         }
      }
      return null;
   }

   private static void send(ICommandSender sender, String key, Object... args) {
      ChatComponentTranslation message = new ChatComponentTranslation(PREFIX + key, args);
      if (key.endsWith("fail") || "notfound".equals(key)) {
         message.getChatStyle().setColor(EnumChatFormatting.RED);
      }
      sender.addChatMessage(message);
   }

   @Override
   @SuppressWarnings("rawtypes")
   public List addTabCompletionOptions(ICommandSender sender, String[] args) {
      if (args.length == 1) {
         return getListOfStringsMatchingLastWord(args, "reservoir");
      } else if (args.length == 2) {
         return getListOfStringsMatchingLastWord(args, "get", "set", "inf", "locate");
      } else if (args.length == 3 && "set".equals(args[1])) {
         return getListOfStringsMatchingLastWord(args, "amount", "capacity", "type");
      } else if (args.length == 3 && "inf".equals(args[1])) {
         return getListOfStringsMatchingLastWord(args, "toggle", "flow");
      } else if (args.length == 4 && "set".equals(args[1]) && "type".equals(args[2])) {
         List<String> names = new ArrayList<>();
         for (ReservoirType type : ReservoirRuntime.getRegistry().getTypes()) {
            names.add(type.getName());
         }
         return getListOfStringsMatchingLastWord(args, names.toArray(new String[names.size()]));
      }
      return null;
   }

   private static long parseLong(ICommandSender sender, String text, long min, long max) {
      long value;
      try {
         value = Long.parseLong(text);
      } catch (NumberFormatException e) {
         throw new NumberInvalidException("commands.generic.num.invalid", new Object[]{text});
      }
      if (value < min) {
         throw new NumberInvalidException("commands.generic.num.tooSmall", new Object[]{value, min});
      } else if (value > max) {
         throw new NumberInvalidException("commands.generic.num.tooBig", new Object[]{value, max});
      }
      return value;
   }
}

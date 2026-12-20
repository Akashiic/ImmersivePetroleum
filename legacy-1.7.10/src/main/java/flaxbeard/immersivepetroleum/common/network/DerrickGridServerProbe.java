package flaxbeard.immersivepetroleum.common.network;

import com.mojang.authlib.GameProfile;
import flaxbeard.immersivepetroleum.ImmersivePetroleum;
import flaxbeard.immersivepetroleum.common.gui.ContainerDerrick;
import flaxbeard.immersivepetroleum.common.machine.derrick.DerrickGrid;
import flaxbeard.immersivepetroleum.common.tile.TileEntityDerrick;
import flaxbeard.immersivepetroleum.common.tile.TileEntityWell;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.Arrays;
import java.util.UUID;
import net.minecraft.inventory.Container;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;

public final class DerrickGridServerProbe {
   private DerrickGridServerProbe() {
   }

   public static void verify(WorldServer world, TileEntityDerrick machine) {
      TileEntityWell well = machine.getWell();
      require(well != null && well.getPipeUnits() == 0 && well.getWellPipeLength() == 0, "pristine Well required");
      NBTTagCompound machineBefore = new NBTTagCompound();
      machine.writeToNBT(machineBefore);
      NBTTagCompound wellBefore = new NBTTagCompound();
      well.writeToNBT(wellBefore);
      FakePlayer player = FakePlayerFactory.get(world, new GameProfile(UUID.fromString("08e23e30-9d47-43de-b1eb-585880139ba9"), "[IPGridProbe]"));
      Container previous = player.openContainer;
      player.setPosition(machine.xCoord + 0.5, machine.yCoord + 0.5, machine.zCoord + 0.5);
      ContainerDerrick menu = new ContainerDerrick(player.inventory, machine);
      menu.windowId = 77;
      player.openContainer = menu;

      try {
         menu.detectAndSendChanges();
         require(menu.gridEditable && menu.gridSessionToken != 0L, "editor unavailable");
         DerrickGrid chosen = DerrickGrid.directional(2386, 2382, 2384);
         DerrickGridMessage good = request(menu, chosen);
         DerrickGridMessage wrongToken = request(menu, chosen);
         wrongToken.token ^= 1L;
         require(!menu.applyGridRequest(player, wrongToken, 10L), "forged token admitted");
         DerrickGridMessage wrongWindow = request(menu, chosen);
         wrongWindow.windowId++;
         require(!menu.applyGridRequest(player, wrongWindow, 10L), "wrong window admitted");
         require(menu.applyGridRequest(player, good, 10L), "valid directional plan rejected");
         require(well.getAdditionalPipes() == 7 && well.getTappedColumns().size() == 4, "directional cost/taps mismatch");
         require(!menu.applyGridRequest(player, good, 20L), "stale replay admitted");
         require(menu.gridResult == 3, "stale reply missing");
         DerrickGridMessage malformed = request(menu, chosen);
         malformed.perforationA = 0;
         require(!menu.applyGridRequest(player, malformed, 30L), "off-route perforation admitted");
         require(menu.gridResult == 4, "invalid descriptor reply missing");
         require(!menu.applyGridRequest(player, request(menu, chosen), 31L), "rate limit bypassed");
         require(menu.gridResult == 5, "rate limit reply missing");
         player.setPosition(machine.xCoord + 40, machine.yCoord, machine.zCoord);
         require(!menu.applyGridRequest(player, request(menu, chosen), 40L), "out-of-range player admitted");
         player.setPosition(machine.xCoord + 0.5, machine.yCoord + 0.5, machine.zCoord + 0.5);
         player.openContainer = previous;
         require(!menu.applyGridRequest(player, request(menu, chosen), 40L), "closed window admitted");
         player.openContainer = menu;
         well.loadPipeItem();
         require(!menu.applyGridRequest(player, request(menu, chosen), 50L), "drilling topology changed after pipe debit");
         require(menu.gridResult == 2, "locked reply missing");
         require(machine.getEnergyStored() == machineBefore.getCompoundTag("machineState").getInteger("energy"), "editor spent energy");
         NBTTagCompound saved = new NBTTagCompound();
         machine.writeToNBT(saved);
         TileEntityDerrick restored = new TileEntityDerrick();
         restored.readFromNBT(saved);
         require(Arrays.equals(chosen.toByteArray(), restored.getConfiguredGrid().toByteArray()), "grid lost in NBT roundtrip");
         ImmersivePetroleum.logger.info("DERRICK_GRID_SERVER_PROBE_PASS wire=20 taps=4 additionalPipes=7 stale=true token=true range=true locked=true");
      } finally {
         menu.onContainerClosed(player);
         player.openContainer = previous;
         machine.readFromNBT(machineBefore);
         machine.markDirty();
         well.readFromNBT(wellBefore);
         well.markDirty();
      }

      require(well.getPipeUnits() == 0 && well.getWellPipeLength() == 0 && well.getAdditionalPipes() == 0, "probe did not restore vertical pristine Well");
   }

   private static DerrickGridMessage request(ContainerDerrick menu, DerrickGrid grid) {
      menu.detectAndSendChanges();
      DerrickGridMessage outgoing = new DerrickGridMessage(menu.windowId, menu.gridSessionToken, menu.gridRevision, grid);
      ByteBuf bytes = Unpooled.buffer();

      DerrickGridMessage var5;
      try {
         outgoing.toBytes(bytes);
         DerrickGridMessage decoded = new DerrickGridMessage();
         decoded.fromBytes(bytes);
         require(decoded.isValid(), "wire decode failed");
         var5 = decoded;
      } finally {
         bytes.release();
      }

      return var5;
   }

   private static void require(boolean condition, String message) {
      if (!condition) {
         throw new IllegalStateException("Derrick grid probe: " + message);
      }
   }
}

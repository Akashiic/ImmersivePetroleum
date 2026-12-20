package flaxbeard.immersivepetroleum.common.machine.distillation;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class DistillationDeliveryLedger {
   private List<DistillationDeliveryLedger.Entry> batch = Collections.emptyList();
   private int cursor;
   private int headRemaining;
   private long outstanding;
   private DistillationDeliveryLedger.Phase phase = DistillationDeliveryLedger.Phase.EMPTY;
   private DistillationDeliveryLedger.Ticket inFlight;
   private DistillationDeliveryLedger.Entry uncertainReservation;

   public DistillationDeliveryLedger.Phase getPhase() {
      return this.phase;
   }

   public long getOutstandingCount() {
      return this.outstanding;
   }

   public boolean canAdmit() {
      return this.phase == DistillationDeliveryLedger.Phase.EMPTY;
   }

   public boolean canOffer() {
      return this.phase == DistillationDeliveryLedger.Phase.READY;
   }

   public DistillationDeliveryLedger.Entry peek() {
      if (!this.canOffer()) {
         throw new IllegalStateException("no ready entry");
      } else {
         return new DistillationDeliveryLedger.Entry(this.batch.get(this.cursor).itemId, this.headRemaining);
      }
   }

   public static DistillationDeliveryLedger.Snapshot decoded(
      List<DistillationDeliveryLedger.Entry> pending, DistillationDeliveryLedger.Phase phase, DistillationDeliveryLedger.Entry reservation
   ) {
      if (pending != null && phase != null) {
         for (DistillationDeliveryLedger.Entry entry : pending) {
            if (entry == null) {
               throw new IllegalArgumentException("null pending");
            }
         }

         if (pending.isEmpty() != (phase == DistillationDeliveryLedger.Phase.EMPTY)) {
            throw new IllegalArgumentException("empty/phase mismatch");
         } else {
            boolean unresolved = phase == DistillationDeliveryLedger.Phase.IN_FLIGHT || phase == DistillationDeliveryLedger.Phase.UNCERTAIN;
            if (unresolved != (reservation != null)) {
               throw new IllegalArgumentException("reservation/phase mismatch");
            } else if (reservation == null || reservation.itemId.equals(pending.get(0).itemId) && reservation.count <= pending.get(0).count) {
               return new DistillationDeliveryLedger.Snapshot(pending, phase, reservation);
            } else {
               throw new IllegalArgumentException("reservation does not belong to pending head");
            }
         }
      } else {
         throw new IllegalArgumentException("snapshot fields");
      }
   }

   public void admit(List<DistillationDeliveryLedger.Entry> produced) {
      if (!this.canAdmit()) {
         throw new IllegalStateException("previous batch unresolved");
      } else if (produced == null) {
         throw new IllegalArgumentException("produced");
      } else {
         List<DistillationDeliveryLedger.Entry> copy = new ArrayList<>(produced.size());
         long count = 0L;

         for (DistillationDeliveryLedger.Entry entry : produced) {
            if (entry == null) {
               throw new IllegalArgumentException("null produced entry");
            }

            count = Math.addExact(count, (long)entry.count);
            copy.add(entry);
         }

         this.batch = copy;
         this.cursor = 0;
         this.outstanding = count;
         this.headRemaining = copy.isEmpty() ? 0 : copy.get(0).count;
         this.phase = copy.isEmpty() ? DistillationDeliveryLedger.Phase.EMPTY : DistillationDeliveryLedger.Phase.READY;
      }
   }

   public DistillationDeliveryLedger.Ticket begin(int maximum) {
      if (maximum <= 0) {
         throw new IllegalArgumentException("positive offer limit required");
      } else if (!this.canOffer()) {
         throw new IllegalStateException("not ready for publication");
      } else {
         DistillationDeliveryLedger.Entry head = this.batch.get(this.cursor);
         this.inFlight = new DistillationDeliveryLedger.Ticket(new DistillationDeliveryLedger.Entry(head.itemId, Math.min(maximum, this.headRemaining)));
         this.phase = DistillationDeliveryLedger.Phase.IN_FLIGHT;
         return this.inFlight;
      }
   }

   public void acknowledge(DistillationDeliveryLedger.Ticket ticket, int confirmed) {
      this.requireLive(ticket);
      if (confirmed >= 0 && confirmed <= ticket.offer.count) {
         this.outstanding -= confirmed;
         this.headRemaining -= confirmed;
         this.inFlight = null;
         if (this.headRemaining == 0) {
            this.cursor++;
            if (this.cursor < this.batch.size()) {
               this.headRemaining = this.batch.get(this.cursor).count;
            }
         }

         if (this.outstanding == 0L) {
            this.batch = Collections.emptyList();
            this.cursor = 0;
            this.phase = DistillationDeliveryLedger.Phase.EMPTY;
         } else {
            this.phase = DistillationDeliveryLedger.Phase.READY;
         }
      } else {
         this.markUncertain(ticket);
         throw new IllegalArgumentException("impossible delivery acknowledgement");
      }
   }

   public void markUncertain(DistillationDeliveryLedger.Ticket ticket) {
      this.requireLive(ticket);
      this.uncertainReservation = ticket.offer;
      this.inFlight = null;
      this.phase = DistillationDeliveryLedger.Phase.UNCERTAIN;
   }

   private void requireLive(DistillationDeliveryLedger.Ticket ticket) {
      if (this.phase != DistillationDeliveryLedger.Phase.IN_FLIGHT || ticket == null || this.inFlight != ticket) {
         throw new IllegalStateException("stale, foreign or resolved reservation");
      }
   }

   public DistillationDeliveryLedger.Snapshot snapshot() {
      List<DistillationDeliveryLedger.Entry> pending = new ArrayList<>(this.batch.size() - this.cursor);
      if (this.outstanding > 0L) {
         pending.add(new DistillationDeliveryLedger.Entry(this.batch.get(this.cursor).itemId, this.headRemaining));

         for (int i = this.cursor + 1; i < this.batch.size(); i++) {
            pending.add(this.batch.get(i));
         }
      }

      DistillationDeliveryLedger.Entry reservation = this.phase == DistillationDeliveryLedger.Phase.IN_FLIGHT ? this.inFlight.offer : this.uncertainReservation;
      return new DistillationDeliveryLedger.Snapshot(pending, this.phase, reservation);
   }

   public static DistillationDeliveryLedger restore(DistillationDeliveryLedger.Snapshot saved) {
      if (saved == null) {
         throw new IllegalArgumentException("saved");
      } else {
         DistillationDeliveryLedger result = new DistillationDeliveryLedger();
         result.admit(saved.pending);
         if (saved.phase == DistillationDeliveryLedger.Phase.IN_FLIGHT || saved.phase == DistillationDeliveryLedger.Phase.UNCERTAIN) {
            result.uncertainReservation = saved.reservation;
            result.phase = DistillationDeliveryLedger.Phase.UNCERTAIN;
         }

         return result;
      }
   }

   public static final class Entry {
      private final String itemId;
      private final int count;

      public Entry(String itemId, int count) {
         if (itemId == null || !itemId.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
            throw new IllegalArgumentException("canonical item identity required");
         } else if (count <= 0) {
            throw new IllegalArgumentException("positive count required");
         } else {
            this.itemId = itemId;
            this.count = count;
         }
      }

      public String getItemId() {
         return this.itemId;
      }

      public int getCount() {
         return this.count;
      }
   }

   public static enum Phase {
      EMPTY,
      READY,
      IN_FLIGHT,
      UNCERTAIN;
   }

   public static final class Snapshot {
      private final List<DistillationDeliveryLedger.Entry> pending;
      private final DistillationDeliveryLedger.Phase phase;
      private final DistillationDeliveryLedger.Entry reservation;

      private Snapshot(List<DistillationDeliveryLedger.Entry> pending, DistillationDeliveryLedger.Phase phase, DistillationDeliveryLedger.Entry reservation) {
         this.pending = Collections.unmodifiableList(new ArrayList<>(pending));
         this.phase = phase;
         this.reservation = reservation;
      }

      public List<DistillationDeliveryLedger.Entry> getPending() {
         return this.pending;
      }

      public DistillationDeliveryLedger.Phase getPhase() {
         return this.phase;
      }

      public DistillationDeliveryLedger.Entry getReservation() {
         return this.reservation;
      }
   }

   public static final class Ticket {
      private final DistillationDeliveryLedger.Entry offer;

      private Ticket(DistillationDeliveryLedger.Entry offer) {
         this.offer = offer;
      }

      public DistillationDeliveryLedger.Entry getOffer() {
         return this.offer;
      }
   }
}

package com.hristrix.personage.city;

import com.hristrix.personage.text.RpText;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;

public final class CityWire {
   public static final int PAGE_SIZE = 5;

   private CityWire() {
   }

   public record Ballot(UUID id, RpText question, List<CityWire.Choice> choices, int ownChoice, long deadline, long closedAt, String status) {
   }

   public record Choice(UUID id, String text, int votes) {
   }

   public record Entry(UUID target, String name, long sent, String status) {
   }

   public record Letter(String town, String color, String consul, UUID townId, UUID sender, long deadline) {
   }

   public record Packet(String json) implements CustomPacketPayload {
      public static final Type<CityWire.Packet> ID = new Type(Identifier.fromNamespaceAndPath("personage", "city_193"));
      public static final StreamCodec<RegistryFriendlyByteBuf, CityWire.Packet> CODEC = StreamCodec.composite(
         ByteBufCodecs.stringUtf8(36000), CityWire.Packet::json, CityWire.Packet::new
      );

      public Type<CityWire.Packet> type() {
         return ID;
      }
   }

   public record Person(UUID id, String name, String account, boolean online, boolean consul) {
   }

   public record Request(String action, UUID target, String name, String color, List<String> options, int value, int offset) {
   }

   public record View(
      String name,
      String color,
      String consul,
      boolean steward,
      boolean canFound,
      int occupied,
      int reserved,
      int free,
      int limit,
      int nobles,
      CityWire.Letter invitation,
      CityWire.Letter transfer,
      long transferPending,
      List<CityWire.Person> members,
      List<CityWire.Person> nearby,
      int nearbyCount,
      List<CityWire.Person> successors,
      List<CityWire.Entry> pending,
      List<CityWire.Entry> history,
      int historySize,
      CityWire.Ballot election,
      CityWire.Ballot current,
      List<CityWire.Ballot> archived,
      int archivedSize,
      int offset,
      RpText message,
      boolean error
   ) {
   }
}

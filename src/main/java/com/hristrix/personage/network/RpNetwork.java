package com.hristrix.personage.network;

import com.hristrix.personage.character.Experience;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.data.RpConfig;
import com.hristrix.personage.gameplay.Equipment;
import com.hristrix.personage.quest.QuestCatalog;
import com.hristrix.personage.text.RpText;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type;
import net.minecraft.resources.Identifier;

public final class RpNetwork {
   private static final Map<UUID, RpNetwork.Name> CLIENT_NAMES = new ConcurrentHashMap<>();
   private static volatile RpNetwork.View clientView;

   private RpNetwork() {
   }

   public static void updateClientView(RpNetwork.View view) {
      clientView = view;
      updateNames(view == null ? Map.of() : view.names());
   }

   public static long clientTimer(String key) {
      return clientView == null ? 0L : clientView.combatTimers().getOrDefault(key, 0L);
   }

   public static int clientRank(Profession role, int lane) {
      RpNetwork.View view = clientView;
      if (view == null) {
         return 0;
      } else {
         int offset = role.name().equals(view.primary()) ? 0 : (role.name().equals(view.secondary()) ? 3 : -1);
         if (offset < 0) {
            return 0;
         } else {
            int[] ranks = view.activeSpec() == 1 ? view.secondSkills() : view.skills();
            return ranks == null ? 0 : SkillTrees.laneRank(ranks, offset, lane);
         }
      }
   }

   public static boolean clientAllowsEquipment(Equipment.Rule rule) {
      RpNetwork.View view = clientView;
      return view != null && !view.customRules()
         ? view.name() != null
            && (rule.stat() == null ? view.level() : view.stats().getOrDefault(rule.stat().name(), 0))
               >= Math.max(0, rule.threshold() - (rule.stat() == Profession.Stat.WIT ? SkillTrees.step(clientRank(Profession.ENCHANTER, 1), 31, 4) : 0))
            && (rule.role() == null || rule.role().name().equals(view.primary()) || rule.role().name().equals(view.secondary()))
         : true;
   }

   public static void updateNames(Map<UUID, RpNetwork.Name> names) {
      CLIENT_NAMES.clear();
      CLIENT_NAMES.putAll(names);
   }

   public static RpNetwork.Name clientName(UUID uuid) {
      return CLIENT_NAMES.get(uuid);
   }

   public record Input(String action, String name, int height, String primary, String secondary, String zone, boolean ranged) {
   }

   public record Name(String name, String color, int height) {
      public Component asText() {
         net.minecraft.network.chat.TextColor format = net.minecraft.network.chat.TextColor.parseColor(this.color).result().orElse(null);
         return format == null ? Component.literal(this.name) : Component.literal(this.name).withStyle(style -> style.withColor(format));
      }
   }

   public record Request(String json) implements CustomPacketPayload {
      public static final Type<RpNetwork.Request> ID = new Type(Identifier.fromNamespaceAndPath("personage", "request_v5"));
      public static final StreamCodec<RegistryFriendlyByteBuf, RpNetwork.Request> CODEC = StreamCodec.composite(
         ByteBufCodecs.stringUtf8(2048), RpNetwork.Request::json, RpNetwork.Request::new
      );

      public Type<RpNetwork.Request> type() {
         return ID;
      }
   }

   public record State(String json) implements CustomPacketPayload {
      public static final Type<RpNetwork.State> ID = new Type(Identifier.fromNamespaceAndPath("personage", "state_v5"));
      public static final StreamCodec<RegistryFriendlyByteBuf, RpNetwork.State> CODEC = StreamCodec.composite(
         ByteBufCodecs.stringUtf8(250000), RpNetwork.State::json, RpNetwork.State::new
      );

      public Type<RpNetwork.State> type() {
         return ID;
      }
   }

   public record View(
      String name,
      int height,
      String primary,
      String secondary,
      int xp,
      int level,
      int xpHere,
      int xpNext,
      int mainPoints,
      int tradePoints,
      Map<String, Integer> stats,
      Map<String, Integer> baseStats,
      List<Experience.XpRow> xpRows,
      List<QuestCatalog.Entry> quests,
      int questsCompleted,
      int playtimeSeconds,
      boolean afk,
      String city,
      List<RpText> members,
      List<String> invitations,
      Map<UUID, RpNetwork.Name> names,
      RpText message,
      Map<String, Long> horns,
      String dungeon,
      boolean totems,
      boolean customRules,
      boolean uncappedXp,
      int xpMultiplier,
      int[] skills,
      Map<String, Long> combatTimers,
      int[] secondSkills,
      int activeSpec,
      long specSwitchUntil,
      int cityLimit,
      RpConfig.Shared settings
   ) {
      /** Settings sent by the server, or the defaults before the first update arrives. */
      public RpConfig.Shared limits() {
         return this.settings == null ? RpConfig.Shared.DEFAULTS : this.settings;
      }

      public String messageText() {
         return this.message == null ? "" : this.message.get();
      }
   }
}

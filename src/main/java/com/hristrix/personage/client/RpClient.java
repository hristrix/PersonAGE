package com.hristrix.personage.client;

import com.hristrix.personage.ability.Horns;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.city.CityWire;
import com.hristrix.personage.client.screen.CharacterScreen;
import com.hristrix.personage.client.screen.StatsScreen;
import com.hristrix.personage.client.ui.MenuTabs;
import com.hristrix.personage.client.ui.RpTheme;
import com.hristrix.personage.gameplay.Equipment;
import com.hristrix.personage.network.RpNetwork;
import com.google.gson.Gson;
import java.util.List;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class RpClient implements ClientModInitializer {
   public static final Gson JSON = new Gson();
   public static RpNetwork.View view;
   private static CharacterScreen draft;

   public void onInitializeClient() {
      MenuTabs.load();
      RpKeys.register();
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> {
         view = null;
         draft = null;
         RpNetwork.updateClientView(null);
      });
      ClientPlayNetworking.registerGlobalReceiver(RpNetwork.State.ID, (packet, context) -> context.client().execute(() -> {
         RpNetwork.View previous = view;
         view = (RpNetwork.View)JSON.fromJson(packet.json(), RpNetwork.View.class);
         RpNetwork.updateClientView(view);
         if (context.client().gui.screen() instanceof CharacterScreen screen) {
            if (view.name() == null || previous == null || previous.name() != null && (!previous.secondary().isBlank() || view.secondary().isBlank())) {
               screen.response(view.messageText());
            } else {
               draft = null;
               context.client().gui.setScreen(new StatsScreen());
            }
         }

         if (context.client().gui.screen() instanceof StatsScreen screenx) {
            screenx.update();
         }
      }));
      ClientPlayNetworking.registerGlobalReceiver(CityWire.Packet.ID, (packet, context) -> context.client().execute(() -> {
         if (context.client().gui.screen() instanceof StatsScreen screen) {
            screen.cityUpdate((CityWire.View)JSON.fromJson(packet.json(), CityWire.View.class));
         }
      }));
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         if (client.player != null && view != null && ClientPlayNetworking.canSend(RpNetwork.Request.ID)) {
            if (view.name() != null) {
               draft = null;
            }

            if (view.name() == null && client.gui.screen() == null && client.player.isAlive()) {
               client.gui.setScreen(draft == null ? (draft = new CharacterScreen()) : draft);
            }

            while (RpKeys.MENU.consumeClick()) {
               if (view.name() == null) {
                  client.gui.setScreen(draft == null ? (draft = new CharacterScreen()) : draft);
               } else if (client.gui.screen() instanceof StatsScreen screen) {
                  screen.onClose();
               } else {
                  client.gui.setScreen(new StatsScreen());
               }
            }

            RpKeys.tabs().forEach((tab, key) -> openTab(client, key, tab));
            while (RpKeys.INVISIBILITY.consumeClick()) {
               if (view.name() != null && client.gui.screen() == null) {
                  command("rp passive invis");
               }
            }
         }
      });
      ItemTooltipCallback.EVENT
         .register(
            (ItemTooltipCallback)(stack, context, type, lines) -> {
               if (view != null) {
                  if (stack.is(Items.GOAT_HORN)) {
                     String id = hornId(stack);
                     if (view.primary().equals(Profession.BARD.name())) {
                        Horns.tooltip(id, (view.activeSpec() == 1 ? view.secondSkills() : view.skills())[1])
                           .forEach(line -> lines.add(Component.literal(line).withStyle(ChatFormatting.GOLD)));
                     }

                     if (id.equals("call") && view.primary().equals(Profession.CARTOGRAPHER.name())) {
                        addRpTooltip(lines, RpTheme.t("personage.tooltip.horse_call"));
                     }

                     if (id.equals("merchant_vex") || id.equals("merchant_ravager")) {
                        addRpTooltip(lines, RpTheme.t(id.equals("merchant_vex") ? "personage.tooltip.summon_vex" : "personage.tooltip.summon_ravager"));
                     }

                     long remaining = hornSeconds(stack);
                     if (remaining > 0L) {
                        lines.add(Component.translatable("personage.tooltip.ready_in", remaining).withStyle(ChatFormatting.AQUA));
                     }
                  }

                  Equipment.tooltip(stack, Math.clamp((long)(RpNetwork.clientRank(Profession.ENCHANTER, 1) - 30), 0, 4))
                     .forEach(line -> addRpTooltip(lines, line));
                  if (stack.is(Items.TIPPED_ARROW)) {
                     addRpTooltip(
                        lines,
                        RpTheme.t("personage.tooltip.tipped_arrow", Items.TIPPED_ARROW.getName(stack), Profession.Stat.WIT.shortText().component(),
                           Math.max(1, Equipment.potionThreshold(stack) - Math.clamp((long)(RpNetwork.clientRank(Profession.ENCHANTER, 1) - 30), 0, 4)))
                     );
                  }

                  if (stack.is(Items.ENCHANTED_GOLDEN_APPLE) || stack.is(Items.TOTEM_OF_UNDYING)) {
                     long remaining = view.combatTimers().getOrDefault("emergency", 0L) - System.currentTimeMillis();
                     addRpTooltip(
                        lines,
                        remaining > 0L
                           ? RpTheme.t("personage.tooltip.emergency_cooldown_ready_in", (remaining + 999L) / 1000L)
                           : RpTheme.t("personage.tooltip.emergency_cooldown")
                     );
                  }
               }
            }
         );
   }

   private static void openTab(Minecraft client, KeyMapping key, Identifier tab) {
      while (key.consumeClick()) {
         if (view.name() != null && client.gui.screen() == null) {
            StatsScreen screen = new StatsScreen(tab);
            if (screen.hasTab(tab)) {
               client.gui.setScreen(screen);
            }
         }
      }
   }

   private static void addRpTooltip(List<Component> lines, String line) {
      if (lines.stream().noneMatch(existing -> existing.getString().equals(line))) {
         lines.add(Component.literal(line).withStyle(ChatFormatting.AQUA));
      }
   }

   private static String hornId(ItemStack stack) {
      ClientLevel world = Minecraft.getInstance().level;
      return Horns.hornId(stack, world == null ? null : world.registryAccess());
   }

   public static long hornSeconds(ItemStack stack) {
      if (view != null && stack.is(Items.GOAT_HORN)) {
         String horn = hornId(stack);
         long until = view.horns().getOrDefault(horn, 0L);
         if (horn.equals("merchant_vex") || horn.equals("merchant_ravager")) {
            until = view.combatTimers().getOrDefault(horn.equals("merchant_vex") ? "vex" : "ravager", 0L);
         }

         return Math.max(0L, (until - System.currentTimeMillis() + 999L) / 1000L);
      } else {
         return 0L;
      }
   }

   public static void send(RpNetwork.Input request) {
      ClientPlayNetworking.send(new RpNetwork.Request(JSON.toJson(request)));
   }

   static void command(String command) {
      ClientPacketListener network = Minecraft.getInstance().getConnection();
      if (network != null) {
         network.sendCommand(command);
      }
   }
}

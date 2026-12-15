package com.hristrix.personage;

import com.hristrix.personage.ability.CombatPassives;
import com.hristrix.personage.ability.Horns;
import com.hristrix.personage.ability.StatPassives;
import com.hristrix.personage.character.Experience;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.Progression;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.character.SpawnZone;
import com.hristrix.personage.city.CityService;
import com.hristrix.personage.city.CityWire;
import com.hristrix.personage.command.RpCommands;
import com.hristrix.personage.content.ContentLoader;
import com.hristrix.personage.content.QuestPackLoader;
import com.hristrix.personage.data.RpConfig;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.gameplay.Gameplay;
import com.hristrix.personage.gameplay.HammerItems;
import com.hristrix.personage.gameplay.XpActions;
import com.hristrix.personage.integration.RpService;
import com.hristrix.personage.network.RpNetwork;
import com.hristrix.personage.quest.QuestCatalog;
import com.hristrix.personage.text.RpText;
import com.hristrix.personage.api.DungeonXpApi;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.ServerStarting;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.ServerStopping;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents.EndTick;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.Join;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Instrument;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.InstrumentComponent;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class RpMod implements ModInitializer {
   public static final Logger LOG = LoggerFactory.getLogger("PersonAGE");
   private static final Map<MinecraftServer, RpData> WORLDS = new WeakHashMap<>();
   private static final Map<UUID, Long> LAST_REQUEST = new HashMap<>();

   public void onInitialize() {
      ContentLoader.load();
      QuestPackLoader.register();
      HammerItems.register();
      PayloadTypeRegistry.serverboundPlay().register(RpNetwork.Request.ID, RpNetwork.Request.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(RpNetwork.State.ID, RpNetwork.State.CODEC);
      PayloadTypeRegistry.clientboundPlay().register(CityWire.Packet.ID, CityWire.Packet.CODEC);
      ServerLifecycleEvents.SERVER_STARTING.register((ServerStarting)server -> {
         RpConfig.load();

         try {
            RpData data = RpData.open(server.getWorldPath(LevelResource.ROOT).resolve("personage/characters.json"));
            data.api = new RpService(server, data);
            WORLDS.put(server, data);
         } catch (IOException var2) {
            throw new UncheckedIOException(var2);
         }
      });
      ServerLifecycleEvents.SERVER_STOPPING.register((ServerStopping)server -> {
         save(server);
         WORLDS.remove(server);
         LAST_REQUEST.clear();
      });
      ServerTickEvents.END_SERVER_TICK.register((EndTick)server -> {
         if (server.getTickCount() % 20 == 0) {
            CityService.update(server);
         }

         if (server.getTickCount() % 100 == 0) {
            save(server);
         }

         if (server.getTickCount() % 40 == 0) {
            server.getPlayerList().getPlayers().forEach(player -> sync(player, RpText.EMPTY));
         }
      });
      ServerPlayConnectionEvents.JOIN.register((Join)(handler, sender, server) -> {
         if (!ServerPlayNetworking.canSend(handler.player, RpNetwork.State.ID)) {
            handler.disconnect(RpText.tr("personage.join.incompatible").componentWithFallback());
         } else {
            refresh(server);
            CityService.notices(server);
         }
      });
      ServerPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, server) -> {
         UUID account = handler.player.getUUID();
         LAST_REQUEST.remove(account);
         Experience.disconnect(account);
         CityService.disconnect(account);
         XpActions.disconnect(account);
         CombatPassives.disconnected(server, account);
         StatPassives.disconnect(account);
      });
      ServerPlayNetworking.registerGlobalReceiver(RpNetwork.Request.ID, (request, context) -> context.server().execute(() -> accept(context.player(), request)));
      Gameplay.register();
      RpCommands.register();
   }

   public static MinecraftServer server(ServerPlayer player) {
      return player.level().getServer();
   }

   public static DungeonXpApi dungeonXp(MinecraftServer server) {
      RpData data = data(server);
      if (data == null) {
         throw new IllegalStateException("RP world data is unavailable");
      } else {
         return data.api.dungeons();
      }
   }

   public static RpData data(MinecraftServer server) {
      return WORLDS.get(server);
   }

   public static RpData data(ServerPlayer player) {
      return data(server(player));
   }

   public static RpData.Hero hero(ServerPlayer player) {
      RpData data = data(player);
      return data == null ? null : data.heroes.get(player.getUUID());
   }

   public static void save(MinecraftServer server) {
      RpData data = data(server);
      if (data != null) {
         try {
            data.save();
         } catch (IOException var3) {
            LOG.error("Unable to save RP world data", var3);
         }
      }
   }

   public static void refresh(MinecraftServer server) {
      List<ServerPlayer> online = server.getPlayerList().getPlayers();
      if (!online.isEmpty()) {
         ClientboundPlayerInfoUpdatePacket packet = new ClientboundPlayerInfoUpdatePacket(EnumSet.of(Action.UPDATE_DISPLAY_NAME), online);

         for (ServerPlayer player : online) {
            player.connection.send(packet);
            sync(player, RpText.EMPTY);
         }
      }
   }

   public static RpNetwork.Name displayName(ServerPlayer player) {
      RpData.Hero hero = hero(player);
      return hero == null ? null : name(data(player), hero);
   }

   private static RpNetwork.Name name(RpData data, RpData.Hero hero) {
      RpData.Village village = data.village(hero);
      return new RpNetwork.Name(hero.name, village == null ? "white" : village.color, hero.height);
   }

   public static void sync(ServerPlayer player, RpText message) {
      if (ServerPlayNetworking.canSend(player, RpNetwork.State.ID)) {
         RpData data = data(player);
         if (data != null) {
            RpData.Hero hero = hero(player);
            RpData.Village village = data.village(hero);
            Map<UUID, RpNetwork.Name> names = new HashMap<>();

            for (ServerPlayer online : server(player).getPlayerList().getPlayers()) {
               RpData.Hero current = data.heroes.get(online.getUUID());
               if (current != null) {
                  names.put(online.getUUID(), name(data, current));
               }
            }

            Map<String, Integer> stats = new LinkedHashMap<>();
            Map<String, Integer> base = new LinkedHashMap<>();
            RpData.Account account = data.accounts.get(player.getUUID());
            long now = System.currentTimeMillis();
            if (hero != null) {
               for (Profession.Stat stat : Profession.Stat.values()) {
                  stats.put(stat.name(), hero.stat(stat));
                  base.put(stat.name(), hero.base(stat));
               }
            }

            List<RpText> members = village == null
               ? List.of()
               : data.heroes
                  .values()
                  .stream()
                  .filter(member -> village.id.equals(member.village))
                  .sorted(java.util.Comparator.comparing(member -> member.name))
                  .map(member -> member.id.equals(village.mayor) ? RpText.tr("personage.city.member_consul", member.name) : RpText.literal(member.name))
                  .toList();
            List<String> invitations = hero == null
               ? List.of()
               : data.villages.values().stream().filter(other -> !other.disbanded && other.invitations.contains(hero.id)).map(other -> other.name).toList();
            int level = hero == null ? 1 : hero.level();
            RpData.Zone zone = zone(player);
            Map<String, Long> horns = new HashMap<>();
            if (hero != null && hero.has(Profession.BARD) && account != null) {
               for (Horns.Horn horn : Horns.Horn.values()) {
                  long until = account.hornCooldowns.getOrDefault(horn.id, 0L);
                  horns.put(horn.id, until);
               }
            }

            Experience.Day day = hero == null ? null : Experience.day(data, player.getUUID());
            List<Experience.XpRow> rows = hero == null
               ? List.of()
               : Arrays.stream(Experience.Source.values())
                  .map(
                     source -> new Experience.XpRow(
                        source.name(),
                        source.text(),
                        day.earned.getOrDefault(source, 0),
                        Experience.limit(data, source),
                        hero.experience.pending.getOrDefault(source, 0),
                        hero.experience.starter.getOrDefault(source, 0)
                     )
                  )
                  .toList();
            List<QuestCatalog.Entry> quests = hero == null ? List.of() : QuestCatalog.view(data, QuestCatalog.board(data, hero, day.date));
            RpNetwork.View view = new RpNetwork.View(
               hero == null ? null : hero.name,
               hero == null ? RpConfig.get().shared().defaultHeight() : hero.height,
               hero == null ? "" : hero.primary.name(),
               hero != null && hero.secondary != null ? hero.secondary.name() : "",
               hero == null ? 0 : hero.xp,
               level,
               Progression.threshold(level),
               Progression.threshold(level + 1),
               hero == null ? 1 : hero.freePoints(true),
               hero == null ? 1 : hero.freePoints(false),
               stats,
               base,
               rows,
               quests,
               day == null ? 0 : day.questsCompleted,
               day == null ? 0 : day.activeSeconds,
               !Experience.active(player, now),
               village == null ? "" : village.name,
               members,
               invitations,
               names,
               message == null || message.isEmpty() ? null : message,
               horns,
               zone == null ? "" : zone.name(),
               zone == null || zone.totems(),
               data.api.hasPolicies(),
               true,
               RpConfig.get().xpMultiplier(),
               hero == null ? new int[6] : hero.skills,
               CombatPassives.timers(player),
               hero == null ? new int[6] : hero.secondSkills,
               hero == null ? 0 : hero.activeSpec,
               hero == null ? 0L : hero.specSwitchUntil,
               village == null ? 0 : SkillTrees.cityLimit(data, village),
               RpConfig.get().shared()
            );
            ServerPlayNetworking.send(player, new RpNetwork.State(RpData.JSON.toJson(view)));
         }
      }
   }

   public static RpData.Zone zone(ServerPlayer player) {
      return zone(player.level(), player.blockPosition());
   }

   public static RpData.Zone zone(ServerLevel world, BlockPos pos) {
      RpData data = data(world.getServer());
      return data == null
         ? null
         : data.zones.values().stream().filter(zone -> zone.contains(world.dimension().identifier().toString(), pos)).findFirst().orElse(null);
   }

   private static void accept(ServerPlayer player, RpNetwork.Request request) {
      long now = System.currentTimeMillis();
      Long recent = LAST_REQUEST.put(player.getUUID(), now);

      try {
         RpNetwork.Input input = (RpNetwork.Input)RpData.JSON.fromJson(request.json(), RpNetwork.Input.class);
         if (input == null || input.action() == null) {
            return;
         }

         if (recent != null && now - recent < 100L && !input.action().equals("allocate") && !input.action().equals("city")) {
            return;
         }

         String var6 = input.action();
         switch (var6) {
            case "create":
               create(player, input);
               break;
            case "secondary":
               selectSecondary(player, input.secondary());
               break;
            case "point":
               point(player, Profession.Stat.valueOf(input.name()));
               break;
            case "allocate":
               if (!SkillTrees.commit(player, (SkillTrees.Draft)RpData.JSON.fromJson(input.name(), SkillTrees.Draft.class))) {
                  sync(player, RpText.tr("personage.points.invalid"));
               }
               break;
            case "switch_spec":
               SkillTrees.switchSpec(player, Integer.parseInt(input.name()));
               break;
            case "xp_claim":
               Experience.claim(player, Experience.Source.valueOf(input.name()));
               break;
            case "quest_accept":
               QuestCatalog.select(player, input.name(), true);
               break;
            case "quest_abandon":
               QuestCatalog.select(player, input.name(), false);
               break;
            case "view":
               sync(player, RpText.EMPTY);
               break;
            case "city":
               CityService.request(player, (CityWire.Request)RpData.JSON.fromJson(input.name(), CityWire.Request.class));
         }
      } catch (JsonParseException | NullPointerException | IllegalArgumentException var8) {
         sync(player, RpText.tr("personage.request.invalid"));
      }
   }

   private static void create(ServerPlayer player, RpNetwork.Input input) {
      if (hero(player) != null) {
         sync(player, RpText.EMPTY);
      } else {
         String name = input.name().strip().replaceAll(" +", " ");
         if (!validName(name) || data(player).heroByName(name) != null) {
            RpConfig.Shared limits = RpConfig.get().shared();
            sync(player, RpText.tr("personage.character.invalid_name", limits.nameMin(), limits.nameMax()));
         } else if (RpConfig.get().shared().validHeight(input.height())) {
            Profession primary = Profession.valueOf(input.primary());
            Profession secondary = Profession.valueOf(input.secondary());
            if (!primary.acceptsSecondary(secondary)) {
               sync(player, RpText.tr("personage.character.invalid_secondary"));
            } else {
               ServerLevel world = server(player).overworld();
               BlockPos spawn = findSpawn(world, SpawnZone.fromRequest(input.zone()));
               if (spawn == null) {
                  sync(player, RpText.tr("personage.character.no_spawn"));
               } else {
                  RpData data = data(player);
                  RpData.Hero created = new RpData.Hero(name, input.height(), primary, secondary);
                  created.ranged = primary == Profession.WARRIOR && input.ranged();
                  data.heroes.put(player.getUUID(), created);
                  data.mark("new hero");
                  save(server(player));
                  player.teleportTo(world, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, Set.of(), player.getYRot(), player.getXRot(), true);
                  if (created.has(Profession.BARD)) {
                     giveStartingHorn(player);
                  }

                  refresh(server(player));
               }
            }
         } else {
            throw new IllegalArgumentException("Invalid height or zone");
         }
      }
   }

   private static void selectSecondary(ServerPlayer player, String requested) {
      RpData.Hero hero = hero(player);
      Profession secondary = Profession.valueOf(requested);
      if (hero != null && hero.secondary == null && hero.primary.acceptsSecondary(secondary)) {
         hero.secondary = secondary;
         data(player).mark("secondary class");
         save(server(player));
         if (secondary == Profession.BARD) {
            giveStartingHorn(player);
         }

         sync(player, RpText.EMPTY);
      } else {
         sync(player, RpText.tr("personage.character.secondary_unavailable"));
      }
   }

   private static void giveStartingHorn(ServerPlayer player) {
      ItemStack horn = new ItemStack(Items.GOAT_HORN);
      ResourceKey<Instrument> key = ResourceKey.create(Registries.INSTRUMENT, Identifier.withDefaultNamespace("sing_goat_horn"));
      horn.set(DataComponents.INSTRUMENT, new InstrumentComponent(player.registryAccess().lookupOrThrow(Registries.INSTRUMENT).getOrThrow(key)));
      player.handleExtraItemsCreatedOnUse(horn);
   }

   public static boolean validName(String name) {
      return RpConfig.get().shared().validName(name);
   }

   static BlockPos findSpawn(ServerLevel world, SpawnZone zone) {
      BlockPos origin = world.getRespawnData().pos();
      BlockPos center = zone.center(origin);

      for (int radius : new int[]{0, 16, 48, 96, 192, 320, 512, 768, 1024}) {
         int[] offsets = radius == 0 ? new int[]{0} : new int[]{-radius, 0, radius};

         for (int dx : offsets) {
            for (int dz : offsets) {
               if (Math.max(Math.abs(dx), Math.abs(dz)) == radius) {
                  BlockPos base = center.offset(dx, 0, dz);
                  if (SpawnZone.withinRange(origin, base) && world.getWorldBorder().isWithinBounds(base)) {
                     world.getChunk(base);
                     BlockPos pos = world.getHeightmapPos(Types.MOTION_BLOCKING_NO_LEAVES, base);
                     BlockState floor = world.getBlockState(pos.below());
                     if (world.getBlockState(pos).isAir()
                        && world.getBlockState(pos.above()).isAir()
                        && floor.isSolidRender()
                        && floor.getFluidState().isEmpty()
                        && !floor.is(Blocks.MAGMA_BLOCK)) {
                        return pos;
                     }
                  }
               }
            }
         }
      }

      return null;
   }

   public static boolean point(ServerPlayer player, Profession.Stat stat) {
      RpData.Hero hero = hero(player);
      if (hero != null && hero.freePoints(stat.main()) > 0 && hero.stat(stat) < hero.base(stat) + 50) {
         hero.points.merge(stat, 1, Integer::sum);
         data(player).mark("allocated point");
         save(server(player));
         sync(player, RpText.EMPTY);
         return true;
      } else {
         return false;
      }
   }
}

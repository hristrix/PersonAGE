package com.hristrix.personage.command;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.character.Experience;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.Progression;
import com.hristrix.personage.city.CityService;
import com.hristrix.personage.city.CityWire;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.gameplay.Gameplay;
import com.hristrix.personage.gameplay.XpActions;
import com.hristrix.personage.quest.QuestCatalog;
import com.hristrix.personage.text.RpText;
import com.hristrix.personage.api.DungeonXpApi;
import com.hristrix.personage.api.DungeonXpApi.Completion;
import com.hristrix.personage.api.DungeonXpApi.Receipt;
import com.hristrix.personage.api.DungeonXpApi.Registration;
import com.hristrix.personage.api.DungeonXpApi.Status;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

public final class RpCommands {
   public static final Set<String> COLORS = Set.of(
      "red",
      "gold",
      "yellow",
      "green",
      "aqua",
      "blue",
      "light_purple",
      "white",
      "gray",
      "dark_green",
      "dark_aqua",
      "dark_purple",
      "dark_red",
      "dark_blue",
      "dark_gray",
      "black"
   );

   private RpCommands() {
   }

   public static void register() {
      CommandRegistrationCallback.EVENT
         .register(
            (CommandRegistrationCallback)(dispatcher, access, environment) -> dispatcher.register(
               (LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                 "rp"
                              )
                              .executes(context -> show(((CommandSourceStack)context.getSource()).getPlayerOrException())))
                           .then(
                              Commands.literal("point")
                                 .then(
                                    Commands.argument("stat", StringArgumentType.word())
                                       .executes(
                                          context -> {
                                             ServerPlayer player = ((CommandSourceStack)context.getSource()).getPlayerOrException();

                                             try {
                                                return RpMod.point(
                                                      player, Profession.Stat.valueOf(StringArgumentType.getString(context, "stat").toUpperCase(Locale.ROOT))
                                                   )
                                                   ? 1
                                                   : fail((CommandSourceStack)context.getSource(), Component.translatable("personage.points.none_free"));
                                             } catch (IllegalArgumentException var3) {
                                                return fail((CommandSourceStack)context.getSource(), Component.translatable("personage.command.choose_stat"));
                                             }
                                          }
                                       )
                                 )
                           ))
                        .then(
                           Commands.literal("passive")
                              .then(
                                 Commands.literal("invis")
                                    .executes(context -> toggleInvisibility(((CommandSourceStack)context.getSource()).getPlayerOrException()))
                              )
                        ))
                     .then(
                        ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                                "city"
                                             )
                                             .then(
                                                Commands.literal("found")
                                                   .then(
                                                      Commands.argument("color", StringArgumentType.word())
                                                         .then(
                                                            Commands.argument("name", StringArgumentType.greedyString())
                                                               .executes(
                                                                  context -> found(
                                                                     ((CommandSourceStack)context.getSource()).getPlayerOrException(),
                                                                     StringArgumentType.getString(context, "name"),
                                                                     StringArgumentType.getString(context, "color")
                                                                  )
                                                               )
                                                         )
                                                   )
                                             ))
                                          .then(
                                             Commands.literal("invite")
                                                .then(
                                                   Commands.argument("hero", StringArgumentType.greedyString())
                                                      .executes(
                                                         context -> invite(
                                                            ((CommandSourceStack)context.getSource()).getPlayerOrException(),
                                                            StringArgumentType.getString(context, "hero")
                                                         )
                                                      )
                                                )
                                          ))
                                       .then(
                                          Commands.literal("accept")
                                             .then(
                                                Commands.argument("name", StringArgumentType.greedyString())
                                                   .executes(
                                                      context -> accept(
                                                         ((CommandSourceStack)context.getSource()).getPlayerOrException(),
                                                         StringArgumentType.getString(context, "name")
                                                      )
                                                   )
                                             )
                                       ))
                                    .then(
                                       Commands.literal("leave").executes(context -> leave(((CommandSourceStack)context.getSource()).getPlayerOrException()))
                                    ))
                                 .then(
                                    Commands.literal("vote")
                                       .then(
                                          Commands.argument("name", StringArgumentType.greedyString())
                                             .executes(
                                                context -> nominate(
                                                   ((CommandSourceStack)context.getSource()).getPlayerOrException(),
                                                   StringArgumentType.getString(context, "name"),
                                                   false
                                                )
                                             )
                                       )
                                 ))
                              .then(
                                 Commands.literal("transfer")
                                    .then(
                                       Commands.argument("name", StringArgumentType.greedyString())
                                          .executes(
                                             context -> nominate(
                                                ((CommandSourceStack)context.getSource()).getPlayerOrException(),
                                                StringArgumentType.getString(context, "name"),
                                                true
                                             )
                                          )
                                    )
                              ))
                           .then(
                              Commands.literal("kick")
                                 .then(
                                    Commands.argument("name", StringArgumentType.greedyString())
                                       .executes(
                                          context -> kick(
                                             ((CommandSourceStack)context.getSource()).getPlayerOrException(), StringArgumentType.getString(context, "name")
                                          )
                                       )
                                 )
                           )
                     ))
                  .then(
                     ((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)((LiteralArgumentBuilder)Commands.literal(
                                                "admin"
                                             )
                                             .requires(source -> source.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)))
                                          .then(
                                             Commands.literal("xp")
                                                .then(
                                                   Commands.argument("amount", IntegerArgumentType.integer(0, 758980))
                                                      .executes(
                                                         context -> {
                                                            ServerPlayer player = ((CommandSourceStack)context.getSource()).getPlayerOrException();
                                                            RpData.Hero hero = RpMod.hero(player);
                                                            if (hero == null) {
                                                               return fail((CommandSourceStack)context.getSource(), Component.translatable("personage.character.create_first"));
                                                            } else {
                                                               hero.xp = Math.min(
                                                                  Progression.threshold(50),
                                                                  hero.xp
                                                                     + Math.min(
                                                                        hero.experience.room(hero.xp), IntegerArgumentType.getInteger(context, "amount")
                                                                     )
                                                               );
                                                               RpMod.data(player).mark("admin xp");
                                                               return changed(player, Component.translatable("personage.admin.test_xp", hero.xp));
                                                            }
                                                         }
                                                      )
                                                )
                                          ))
                                       .then(
                                          ((LiteralArgumentBuilder)Commands.literal("xptest")
                                                .then(
                                                   Commands.literal("quest")
                                                      .executes(context -> testXp(((CommandSourceStack)context.getSource()).getPlayerOrException(), "quest", 0))
                                                ))
                                             .then(
                                                Commands.argument("source", StringArgumentType.word())
                                                   .suggests(
                                                      (context, builder) -> SharedSuggestionProvider.suggest(
                                                         List.of("job", "mining", "playtime", "dungeon"), builder
                                                      )
                                                   )
                                                   .then(
                                                      Commands.argument("value", IntegerArgumentType.integer(1, 100000))
                                                         .executes(
                                                            context -> testXp(
                                                               ((CommandSourceStack)context.getSource()).getPlayerOrException(),
                                                               StringArgumentType.getString(context, "source"),
                                                               IntegerArgumentType.getInteger(context, "value")
                                                            )
                                                         )
                                                   )
                                             )
                                       ))
                                    .then(
                                       Commands.literal("retire")
                                          .executes(
                                             context -> {
                                                ServerPlayer player = ((CommandSourceStack)context.getSource()).getPlayerOrException();
                                                UUID account = player.getUUID();
                                                boolean retired = RpMod.data(player).adminRetire(account);
                                                Experience.disconnect(account);
                                                XpActions.disconnect(account);
                                                return changed(
                                                   player,
                                                   retired
                                                      ? Component.translatable("personage.admin.retired")
                                                      : Component.translatable("personage.admin.quotas_reset")
                                                );
                                             }
                                          )
                                    ))
                                 .then(
                                    ((LiteralArgumentBuilder)Commands.literal("zone")
                                          .then(
                                             Commands.literal("add")
                                                .then(
                                                   Commands.argument("name", StringArgumentType.word())
                                                      .then(
                                                         Commands.argument("from", BlockPosArgument.blockPos())
                                                            .then(
                                                               Commands.argument("to", BlockPosArgument.blockPos())
                                                                  .then(
                                                                     Commands.argument("hardcore", BoolArgumentType.bool())
                                                                        .then(
                                                                           Commands.argument("totems", BoolArgumentType.bool())
                                                                              .executes(
                                                                                 context -> addZone(
                                                                                    (CommandSourceStack)context.getSource(),
                                                                                    StringArgumentType.getString(context, "name"),
                                                                                    BlockPosArgument.getBlockPos(context, "from"),
                                                                                    BlockPosArgument.getBlockPos(context, "to"),
                                                                                    BoolArgumentType.getBool(context, "hardcore"),
                                                                                    BoolArgumentType.getBool(context, "totems")
                                                                                 )
                                                                              )
                                                                        )
                                                                  )
                                                            )
                                                      )
                                                )
                                          ))
                                       .then(Commands.literal("remove").then(Commands.argument("name", StringArgumentType.word()).executes(context -> {
                                          ServerPlayer player = ((CommandSourceStack)context.getSource()).getPlayerOrException();
                                          String name = StringArgumentType.getString(context, "name");
                                          if (RpMod.data(player).zones.remove(name) == null) {
                                             return fail((CommandSourceStack)context.getSource(), Component.translatable("personage.admin.no_such_zone"));
                                          } else {
                                             RpMod.data(player).mark("zone");
                                             return changed(player, Component.translatable("personage.admin.zone_removed"));
                                          }
                                       })))
                                 ))
                              .then(
                                 Commands.literal("site")
                                    .then(
                                       Commands.argument("name", StringArgumentType.word())
                                          .then(
                                             Commands.argument("from", BlockPosArgument.blockPos())
                                                .then(
                                                   Commands.argument("to", BlockPosArgument.blockPos())
                                                      .executes(
                                                         context -> addActivity(
                                                            (CommandSourceStack)context.getSource(),
                                                            StringArgumentType.getString(context, "name"),
                                                            BlockPosArgument.getBlockPos(context, "from"),
                                                            BlockPosArgument.getBlockPos(context, "to"),
                                                            true
                                                         )
                                                      )
                                                )
                                          )
                                    )
                              ))
                           .then(
                              Commands.literal("landmark")
                                 .then(
                                    Commands.argument("name", StringArgumentType.word())
                                       .then(
                                          Commands.argument("from", BlockPosArgument.blockPos())
                                             .then(
                                                Commands.argument("to", BlockPosArgument.blockPos())
                                                   .executes(
                                                      context -> addActivity(
                                                         (CommandSourceStack)context.getSource(),
                                                         StringArgumentType.getString(context, "name"),
                                                         BlockPosArgument.getBlockPos(context, "from"),
                                                         BlockPosArgument.getBlockPos(context, "to"),
                                                         false
                                                      )
                                                   )
                                             )
                                       )
                                 )
                           ))
                        .then(
                           ((LiteralArgumentBuilder)Commands.literal("encounter")
                                 .then(
                                    Commands.literal("start")
                                       .executes(context -> Gameplay.startEncounter(((CommandSourceStack)context.getSource()).getPlayerOrException()))
                                 ))
                              .then(
                                 Commands.literal("finish")
                                    .executes(context -> Gameplay.finishEncounter(((CommandSourceStack)context.getSource()).getPlayerOrException()))
                              )
                        )
                  )
            )
         );
   }

   private static int toggleInvisibility(ServerPlayer player) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero != null && hero.has(Profession.WARRIOR)) {
         hero.warriorInvisibility = !hero.warriorInvisibility;
         return changed(player, Component.translatable(hero.warriorInvisibility ? "personage.invisibility.on" : "personage.invisibility.off"));
      } else {
         return fail(player, Component.translatable("personage.skill.missing"));
      }
   }

   private static int testXp(ServerPlayer player, String source, int value) {
      RpData.Hero hero = RpMod.hero(player);
      if (hero == null) {
         return fail(player, Component.translatable("personage.character.create_first"));
      } else if (source.equals("quest")) {
         return QuestCatalog.testFinish(player) ? 1 : fail(player, Component.translatable("personage.admin.accept_quest_first"));
      } else if (source.equals("dungeon")) {
         if (value > 10) {
            return fail(player, Component.translatable("personage.admin.dungeon_tier"));
         } else {
            DungeonXpApi api = DungeonXpApi.get(RpMod.server(player), 1);
            UUID run = UUID.randomUUID();
            Registration registered = api.register(run, Identifier.fromNamespaceAndPath("personage", "test"), value, Set.of(player.getUUID()));
            if (registered.status() != Status.REGISTERED) {
               return fail(player, Component.translatable("personage.dungeon.status." + registered.status().name().toLowerCase(Locale.ROOT)));
            } else {
               Completion done = api.complete(run, Set.of(hero.id));
               Receipt receipt = (Receipt)done.receiptsByCharacter().get(hero.id);
               if (receipt == null) {
                  return fail(player, Component.translatable("personage.dungeon.status." + done.status().name().toLowerCase(Locale.ROOT)));
               } else {
                  Receipt replay = (Receipt)api.complete(run, Set.of(hero.id)).receiptsByCharacter().get(hero.id);
                  return changed(player, Component.translatable("personage.admin.dungeon_xp", receipt.queued(), replay == null
                     ? Component.translatable("personage.admin.replay_error")
                     : Component.translatable("personage.dungeon.award." + replay.status().name().toLowerCase(Locale.ROOT))));
               }
            }
         }
      } else {
         Experience.Source kind;
         try {
            kind = Experience.Source.valueOf(source.toUpperCase(Locale.ROOT));
         } catch (IllegalArgumentException var10) {
            return fail(player, Component.translatable("personage.command.choose_xp_source"));
         }

         if (kind != Experience.Source.QUEST && kind != Experience.Source.DUNGEON) {
            RpData data = RpMod.data(player);
            Experience.Day day = Experience.day(data, player.getUUID());
            int previous = day.earned.getOrDefault(kind, 0);
            int queued = Experience.enqueue(data, player.getUUID(), hero, kind, value);
            return changed(player, Component.translatable("personage.admin.base_xp", queued, kind.text().component()));
         } else {
            return fail(player, Component.translatable("personage.admin.invalid_source"));
         }
      }
   }

   private static int show(ServerPlayer player) {
      RpMod.sync(player, RpText.EMPTY);
      player.sendSystemMessage(Component.translatable("personage.menu.hint", Component.keybind("key.personage.menu")));
      return 1;
   }

   public static int leave(ServerPlayer player) {
      return city(player, "leave", null, null, null);
   }

   public static int found(ServerPlayer player, String name, String color) {
      return city(player, "found", null, name, color);
   }

   public static int invite(ServerPlayer player, ServerPlayer target) {
      RpData.Hero hero = RpMod.hero(target);
      return city(player, "invite", hero == null ? null : hero.id, null, null);
   }

   private static int invite(ServerPlayer player, String name) {
      return city(player, "invite", CityService.target(player, name), null, null);
   }

   public static int accept(ServerPlayer player, String name) {
      return city(player, "accept", null, name, null);
   }

   public static int nominate(ServerPlayer player, String name, boolean transfer) {
      return city(player, transfer ? "transfer" : "election_vote", CityService.target(player, name), null, null);
   }

   public static int kick(ServerPlayer player, String name) {
      return city(player, "kick", CityService.target(player, name), null, null);
   }

   private static int city(ServerPlayer player, String action, UUID target, String name, String color) {
      return CityService.command(player, new CityWire.Request(action, target, name, color, null, 0, 0));
   }

   private static int addZone(CommandSourceStack source, String name, BlockPos from, BlockPos to, boolean hardcore, boolean totems) throws CommandSyntaxException {
      ServerPlayer player = source.getPlayerOrException();
      RpData data = RpMod.data(player);
      RpData.Zone zone = new RpData.Zone(
         name,
         source.getLevel().dimension().identifier().toString(),
         Math.min(from.getX(), to.getX()),
         Math.min(from.getY(), to.getY()),
         Math.min(from.getZ(), to.getZ()),
         Math.max(from.getX(), to.getX()),
         Math.max(from.getY(), to.getY()),
         Math.max(from.getZ(), to.getZ()),
         hardcore,
         totems
      );
      boolean overlap = data.zones
         .values()
         .stream()
         .filter(other -> !other.name().equals(name) && other.dimension().equals(zone.dimension()))
         .anyMatch(
            other -> other.x1() <= zone.x2()
               && zone.x1() <= other.x2()
               && other.y1() <= zone.y2()
               && zone.y1() <= other.y2()
               && other.z1() <= zone.z2()
               && zone.z1() <= other.z2()
         );
      if (overlap) {
         return fail(player, Component.translatable("personage.admin.zones_overlap"));
      } else {
         data.zones.put(name, zone);
         return changed(player, Component.translatable("personage.admin.zone_saved", name));
      }
   }

   private static int addActivity(CommandSourceStack source, String name, BlockPos from, BlockPos to, boolean site) throws CommandSyntaxException {
      ServerPlayer player = source.getPlayerOrException();
      RpData data = RpMod.data(player);
      RpData.Zone zone = new RpData.Zone(
         name,
         source.getLevel().dimension().identifier().toString(),
         Math.min(from.getX(), to.getX()),
         Math.min(from.getY(), to.getY()),
         Math.min(from.getZ(), to.getZ()),
         Math.max(from.getX(), to.getX()),
         Math.max(from.getY(), to.getY()),
         Math.max(from.getZ(), to.getZ()),
         false,
         true
      );
      (site ? data.buildSites : data.landmarks).put(name, zone);
      return changed(player, Component.translatable(site ? "personage.admin.site_saved" : "personage.admin.landmark_saved", name));
   }

   public static int changed(ServerPlayer player, Component message) {
      RpMod.data(player).mark("command");
      RpMod.save(RpMod.server(player));
      RpMod.refresh(RpMod.server(player));
      player.sendSystemMessage(message);
      return 1;
   }

   public static int fail(ServerPlayer player, Component message) {
      player.sendOverlayMessage(message);
      return 0;
   }

   private static int fail(CommandSourceStack source, Component message) {
      source.sendFailure(message);
      return 0;
   }
}

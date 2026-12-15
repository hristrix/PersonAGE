package com.hristrix.personage.city;

import com.hristrix.personage.RpMod;
import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.command.RpCommands;
import com.hristrix.personage.data.RpConfig;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.gameplay.XpActions;
import com.hristrix.personage.text.RpText;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

public final class CityService {
   private static final Map<UUID, Long> LAST_MUTATION = new HashMap<>();
   private static final Map<UUID, Long> LAST_VIEW = new HashMap<>();

   private CityService() {
   }

   public static void request(ServerPlayer player, CityWire.Request request) {
      if (request != null && request.action() != null) {
         boolean view = request.action().equals("view");
         long now = System.currentTimeMillis();
         Map<UUID, Long> activity = view ? LAST_VIEW : LAST_MUTATION;
         long recent = activity.getOrDefault(player.getUUID(), 0L);
         if (!view || now - recent >= 120L) {
            activity.put(player.getUUID(), now);
            CityService.Result result = !view && now - recent < 100L ? fail(RpText.tr("personage.city.wait")) : action(player, request);
            if (!result.error && !view) {
               commit(player, result);
            }

            publish(player, Math.max(0, request.offset()), result);
         }
      }
   }

   public static void disconnect(UUID player) {
      LAST_MUTATION.remove(player);
      LAST_VIEW.remove(player);
   }

   public static int command(ServerPlayer player, CityWire.Request request) {
      CityService.Result result = action(player, request);
      if (!result.error) {
         commit(player, result);
      }

      player.sendSystemMessage(result.text.component());
      return result.error ? 0 : 1;
   }

   private static void commit(ServerPlayer player, CityService.Result result) {
      MinecraftServer server = RpMod.server(player);
      notices(server);
      RpMod.save(server);
      if (result.refresh) {
         RpMod.refresh(server);
      }
   }

   private static CityService.Result ok(RpText message, boolean refresh) {
      return new CityService.Result(message, false, refresh);
   }

   private static CityService.Result fail(RpText message) {
      return new CityService.Result(message, true, false);
   }

   public static UUID target(ServerPlayer player, String name) {
      ServerPlayer online = RpMod.server(player).getPlayerList().getPlayerByName(name);
      RpData.Hero hero = RpMod.data(player).heroByName(name);
      if (hero == null && online != null) {
         hero = RpMod.hero(online);
      }

      if (hero == null) {
         try {
            UUID id = UUID.fromString(name);
            hero = CityModel.hero(RpMod.data(player), id);
            if (hero == null) {
               hero = RpMod.data(player).heroes.get(id);
            }
         } catch (IllegalArgumentException var5) {
         }
      }

      return hero == null ? null : hero.id;
   }

   private static ServerPlayer online(ServerPlayer player, UUID heroId) {
      return heroId == null ? null : RpMod.server(player).getPlayerList().getPlayers().stream().filter(p -> {
         RpData.Hero h = RpMod.hero(p);
         return h != null && h.id.equals(heroId);
      }).findFirst().orElse(null);
   }

   private static boolean nearby(ServerPlayer player, ServerPlayer other) {
      return other != null && other != player && !other.isSpectator() && player.level() == other.level() && player.distanceToSqr(other) <= RpConfig.get().cityInviteRangeSquared();
   }

   private static CityService.Result action(ServerPlayer player, CityWire.Request request) {
      RpData data = RpMod.data(player);
      RpData.Hero actor = RpMod.hero(player);
      if (actor == null) {
         return fail(RpText.tr("personage.character.create_first"));
      } else {
         long now = System.currentTimeMillis();
         RpData.Village city = data.village(actor);
         if (city != null) {
            CityModel.advance(data, city, now);
         }

         city = data.village(actor);
         if (request.action().equals("view")) {
            return ok(RpText.EMPTY, false);
         } else if (request.action().equals("found") || request.action().equals("edit")) {
            boolean found = request.action().equals("found");
            if (!found || actor.primary == Profession.NOBLE && city == null) {
               if (!found && !CityModel.consul(actor, city)) {
                  return fail(RpText.tr("personage.city.consul_only_edit"));
               } else {
                  String name = request.name() == null ? "" : request.name().strip();
                  String color = request.color() == null ? "" : request.color().toLowerCase(Locale.ROOT);
                  if (RpMod.validName(name) && RpCommands.COLORS.contains(color)) {
                     for (RpData.Village existing : data.villages.values()) {
                        if (existing != city && existing.name.equalsIgnoreCase(name)) {
                           return fail(RpText.tr("personage.city.name_taken"));
                        }
                     }

                     if (found) {
                        city = new RpData.Village();
                        city.mayor = actor.id;
                        city.members.add(actor.id);
                        actor.village = city.id;
                        data.villages.put(city.id, city);
                        XpActions.civic(player, "found");
                     }

                     city.name = name;
                     city.color = color;
                     data.mark("city identity");
                     return ok(found ? RpText.tr("personage.city.founded", name) : RpText.tr("personage.city.updated"), true);
                  } else {
                     return fail(RpText.tr("personage.city.invalid_identity", RpConfig.get().shared().nameMin(), RpConfig.get().shared().nameMax()));
                  }
               }
            } else {
               return fail(RpText.tr("personage.city.found_requires_noble"));
            }
         } else if (request.action().equals("accept") || request.action().equals("decline")) {
            RpData.Village offer = CityModel.invitation(data, actor.id);
            if (offer != null) {
               CityModel.advance(data, offer, now);
            }

            if (city == null
               && offer != null
               && !offer.disbanded
               && offer.invitations.contains(actor.id)
               && (request.target() == null || offer.id.equals(request.target()))
               && (request.name() == null || request.name().isBlank() || offer.name.equalsIgnoreCase(request.name()))) {
               if (request.action().equals("decline")) {
                  CityModel.closeInvitation(data, offer, actor.id, "declined");
                  return ok(RpText.tr("personage.city.invite_declined"), false);
               } else {
                  return !data.join(actor, offer) ? fail(RpText.tr("personage.city.no_reserved_place")) : ok(RpText.tr("personage.city.joined", offer.name), true);
               }
            } else {
               return fail(RpText.tr("personage.city.no_invite"));
            }
         } else if (city != null && city.members.contains(actor.id)) {
            boolean steward = CityModel.consul(actor, city);
            RpData.Hero target = CityModel.hero(data, request.target());
            String color = request.action();
            switch (color) {
               case "invite":
                  if (!steward) {
                     return fail(RpText.tr("personage.city.consul_only_invite"));
                  } else if (CityModel.free(data, city) == 0) {
                     return fail(RpText.tr("personage.city.full"));
                  } else {
                     if (target != null && target.village == null && CityModel.invitation(data, target.id) == null && nearby(player, online(player, target.id))
                        )
                      {
                        CityModel.sendInvitation(data, city, target, now);
                        XpActions.civic(player, "invite:" + target.id);
                        return ok(RpText.tr("personage.city.invite_sent", target.name), false);
                     }

                     return fail(RpText.tr("personage.city.invite_target", RpConfig.get().cityInviteRange()));
                  }
               case "cancel":
                  if (steward && request.target() != null && city.invitations.contains(request.target())) {
                     CityModel.closeInvitation(data, city, request.target(), "cancelled");
                     return ok(RpText.tr("personage.city.invite_cancelled"), false);
                  }

                  return fail(RpText.tr("personage.city.invite_inactive"));
               case "kick":
                  if (steward && target != null && target != actor && city.id.equals(target.village) && city.members.contains(target.id)) {
                     CityModel.leave(data, target, now);
                     CityModel.notice(data, target.id, RpText.tr("personage.city.notice.kicked", city.name));
                     return ok(RpText.tr("personage.city.kicked"), true);
                  }

                  return fail(RpText.tr("personage.city.kick_target"));
               case "transfer":
                  if (steward
                     && target != null
                     && target != actor
                     && target.primary == Profession.NOBLE
                     && city.id.equals(target.village)
                     && city.members.contains(target.id)
                     && nearby(player, online(player, target.id))) {
                     if (city.transfer != null) {
                        return fail(RpText.tr("personage.city.transfer_exists"));
                     }

                     city.transfer = new CityModel.Transfer(actor.id, target.id, now + RpConfig.get().consulTransferMillis());
                     CityModel.notice(data, target.id, RpText.tr("personage.city.notice.transfer_offer", city.name, RpText.menuKey(), Math.max(1L, (RpConfig.get().consulTransferMillis() + 59999L) / 60000L)));
                     data.mark("city transfer");
                     return ok(RpText.tr("personage.city.transfer_sent"), false);
                  }

                  return fail(RpText.tr("personage.city.transfer_target", RpConfig.get().cityInviteRange()));
               case "transfer_cancel":
                  if (steward && city.transfer != null) {
                     CityModel.closeTransfer(data, city, RpText.tr("personage.city.notice.transfer_cancelled"));
                     return ok(RpText.tr("personage.city.transfer_cancelled"), false);
                  }

                  return fail(RpText.tr("personage.city.no_transfer"));
               case "transfer_accept":
               case "transfer_decline":
                  CityModel.Transfer transfer = city.transfer;
                  if (transfer != null
                     && transfer.to().equals(actor.id)
                     && actor.primary == Profession.NOBLE
                     && transfer.from().equals(request.target())
                     && transfer.deadline() == parseMillis(request.name())) {
                     if (request.action().equals("transfer_decline")) {
                        CityModel.closeTransfer(data, city, RpText.tr("personage.city.notice.transfer_declined", actor.name));
                        return ok(RpText.tr("personage.city.transfer_declined"), false);
                     }

                     ServerPlayer former = online(player, transfer.from());
                     CityModel.appoint(data, city, actor.id);
                     if (former != null) {
                        XpActions.civic(former, "transfer:" + actor.id);
                     }

                     return ok(RpText.tr("personage.city.you_are_consul"), true);
                  }

                  return fail(RpText.tr("personage.city.transfer_invalid"));
               case "abdicate":
                  if (!steward) {
                     return fail(RpText.tr("personage.city.consul_only_abdicate"));
                  }

                  CityModel.beginElection(data, city, actor.id, now);
                  return ok(RpText.tr("personage.city.abdicated"), true);
               case "leave":
                  CityModel.leave(data, actor, now);
                  return ok(RpText.tr("personage.city.left"), true);
               case "disband":
                  if (!steward) {
                     return fail(RpText.tr("personage.city.consul_only_disband"));
                  }

                  CityModel.disband(data, city, now);
                  return ok(RpText.tr("personage.city.disbanded"), true);
               case "election_vote":
                  if (city.electionDeadline != 0L && target != null && CityModel.candidates(data, city).contains(target)) {
                     city.votes.put(actor.id, target.id);
                     data.mark("city election vote");
                     return ok(RpText.tr("personage.city.vote_saved"), false);
                  }

                  return fail(RpText.tr("personage.city.election_inactive"));
               case "poll_create":
                  if (steward && city.activePoll == null) {
                     String question = request.name() == null ? "" : request.name().strip();
                     List<String> options = request.options() == null ? List.of() : request.options();
                     if (!question.isEmpty()
                        && question.length() <= 110
                        && options.size() >= 2
                        && options.size() <= 4
                        && request.value() >= 5
                        && request.value() <= 10080
                        && !options.stream().anyMatch(option -> option == null || option.isBlank() || option.strip().length() > 55)
                        && options.stream().map(option -> option.strip().toLowerCase(Locale.ROOT)).distinct().count() == options.size()) {
                        CityModel.Poll poll = new CityModel.Poll();
                        poll.question = question;
                        poll.options = options.stream().map(String::strip).toList();
                        poll.deadline = now + request.value() * 60000L;
                        city.activePoll = poll;

                        for (UUID id : city.members) {
                           CityModel.notice(data, id, RpText.tr("personage.city.notice.poll_opened", city.name, RpText.menuKey()));
                        }

                        data.mark("city poll");
                        return ok(RpText.tr("personage.city.poll_opened"), false);
                     } else {
                        return fail(RpText.tr("personage.city.poll_invalid"));
                     }
                  } else {
                     return fail(RpText.tr("personage.city.poll_consul_only"));
                  }
               case "poll_vote":
               case "poll_finish":
               case "poll_delete":
                  CityModel.Poll poll = city.activePoll;
                  if (poll != null && poll.id.equals(request.target())) {
                     if (request.action().equals("poll_vote")) {
                        if (request.value() >= 0 && request.value() < poll.options.size()) {
                           poll.votes.put(actor.id, request.value());
                           data.mark("city poll vote");
                           return ok(RpText.tr("personage.city.vote_saved"), false);
                        }

                        return fail(RpText.tr("personage.city.poll_choice_invalid"));
                     }

                     if (!steward) {
                        return fail(RpText.tr("personage.city.poll_consul_manage"));
                     }

                     if (request.action().equals("poll_finish")) {
                        CityModel.closePoll(data, city, now, "early");
                     } else {
                        city.activePoll = null;
                        data.mark("city poll deleted");
                     }

                     return ok(RpText.tr("personage.city.poll_closed"), false);
                  }

                  return fail(RpText.tr("personage.city.poll_inactive"));
               default:
                  return fail(RpText.tr("personage.city.unknown_action"));
            }
         } else {
            return fail(RpText.tr("personage.city.not_member"));
         }
      }
   }

   private static long parseMillis(String value) {
      if (value == null) {
         return -1L;
      } else {
         try {
            return Long.parseLong(value);
         } catch (NumberFormatException var2) {
            return -1L;
         }
      }
   }

   public static void update(MinecraftServer server) {
      RpData data = RpMod.data(server);
      if (data != null) {
         long now = System.currentTimeMillis();
         HashMap<UUID, UUID> mayors = new HashMap<>();
         List.copyOf(data.villages.values()).forEach(city -> {
            UUID before = city.mayor;
            CityModel.advance(data, city, now);
            if (!Objects.equals(before, city.mayor) || city.disbanded) {
               mayors.put(city.id, before);
            }
         });
         notices(server);
         if (!mayors.isEmpty()) {
            RpMod.refresh(server);
         }
      }
   }

   public static void notices(MinecraftServer server) {
      RpData data = RpMod.data(server);

      for (ServerPlayer player : server.getPlayerList().getPlayers()) {
         RpData.Hero hero = RpMod.hero(player);
         if (hero != null) {
            List<String> messages = data.cityNotices.remove(hero.id);
            if (messages != null) {
               messages.forEach(message -> player.sendSystemMessage(RpText.decode(message).component()));
               data.mark("delivered city notices");
            }
         }
      }
   }

   private static void publish(ServerPlayer player, int offset, CityService.Result result) {
      if (ServerPlayNetworking.canSend(player, CityWire.Packet.ID)) {
         RpData.Hero hero = RpMod.hero(player);
         if (hero != null) {
            RpData data = RpMod.data(player);
            RpData.Village city = data.village(hero);
            boolean steward = CityModel.consul(hero, city);
            ArrayList<CityWire.Person> members = new ArrayList<>();
            ArrayList<CityWire.Person> candidates = new ArrayList<>();
            ArrayList<CityWire.Person> successors = new ArrayList<>();
            int nobleMembers = 0;
            RpData.Village invitation = CityModel.invitation(data, hero.id);
            CityWire.Letter letter = invitation == null
               ? null
               : new CityWire.Letter(invitation.name, invitation.color, CityModel.name(data, invitation.mayor), invitation.id, invitation.mayor, 0L);
            CityWire.Letter transfer = city != null && city.transfer != null && city.transfer.to().equals(hero.id)
               ? new CityWire.Letter(city.name, city.color, CityModel.name(data, city.mayor), city.id, city.transfer.from(), city.transfer.deadline())
               : null;
            if (city != null) {
               for (UUID memberId : city.members) {
                  RpData.Hero member = CityModel.hero(data, memberId);
                  if (member != null) {
                     ServerPlayer online = online(player, memberId);
                     CityWire.Person person = person(member, online, memberId.equals(city.mayor));
                     members.add(person);
                     if (member.primary == Profession.NOBLE) {
                        nobleMembers++;
                     }

                     if (steward && member.primary == Profession.NOBLE && nearby(player, online)) {
                        successors.add(person);
                     }
                  }
               }

               if (steward && CityModel.free(data, city) > 0) {
                  for (ServerPlayer onlinex : RpMod.server(player).getPlayerList().getPlayers()) {
                     RpData.Hero other = RpMod.hero(onlinex);
                     if (other != null && other.village == null && nearby(player, onlinex) && CityModel.invitation(data, other.id) == null) {
                        candidates.add(person(other, onlinex, false));
                     }
                  }
               }
            }

            Comparator<CityWire.Person> names = Comparator.comparing(CityWire.Person::name, String.CASE_INSENSITIVE_ORDER);
            members.sort(Comparator.comparing(CityWire.Person::consul).reversed().thenComparing(names));
            candidates.sort(names);
            successors.sort(names);
            int historySize = steward ? city.invitationHistory.size() : 0;
            List<CityWire.Entry> history = steward
               ? city.invitationHistory.sequencedValues().reversed().stream().skip(offset).limit(5L).map(CityService::entry).toList()
               : List.of();
            List<CityWire.Entry> pending = steward
               ? city.invitationHistory.sequencedValues().reversed().stream().filter(row -> row.status().equals("pending")).map(CityService::entry).toList()
               : List.of();
            List<CityModel.Poll> polls = city == null ? List.of() : city.pollHistory.reversed();
            CityWire.Ballot election = city != null && city.electionDeadline != 0L ? election(data, city, hero) : null;
            CityWire.Ballot current = city != null && city.activePoll != null ? ballot(city.activePoll, hero.id) : null;
            List<CityWire.Ballot> archived = page(polls, offset).stream().map(poll -> ballot(poll, hero.id)).toList();
            CityWire.View view = new CityWire.View(
               city == null ? "" : city.name,
               city == null ? "white" : city.color,
               city == null ? "—" : CityModel.name(data, city.mayor),
               steward,
               hero.primary == Profession.NOBLE && city == null,
               members.size(),
               city == null ? 0 : city.invitations.size(),
               city == null ? 0 : CityModel.free(data, city),
               city == null ? 0 : SkillTrees.cityLimit(data, city),
               nobleMembers,
               letter,
               transfer,
               steward && city.transfer != null ? city.transfer.deadline() : 0L,
               members,
               page(candidates, offset),
               candidates.size(),
               successors,
               pending,
               history,
               historySize,
               election,
               current,
               archived,
               polls.size(),
               offset,
               result.text,
               result.error
            );
            ServerPlayNetworking.send(player, new CityWire.Packet(RpData.JSON.toJson(view)));
         }
      }
   }

   private static CityWire.Person person(RpData.Hero hero, ServerPlayer player, boolean consul) {
      return new CityWire.Person(hero.id, hero.name, player == null ? hero.id.toString() : player.getGameProfile().name(), player != null, consul);
   }

   private static CityWire.Entry entry(CityModel.Invitation value) {
      return new CityWire.Entry(value.target(), value.name(), value.sent(), value.status());
   }

   private static <T> List<T> page(List<T> rows, int offset) {
      int start = Math.min(rows.size(), offset);
      return rows.subList(start, start + Math.min(5, rows.size() - start));
   }

   private static CityWire.Ballot election(RpData data, RpData.Village city, RpData.Hero hero) {
      ArrayList<CityWire.Choice> choices = new ArrayList<>();
      int selected = -1;

      for (RpData.Hero candidate : CityModel.candidates(data, city)) {
         if (candidate.id.equals(city.votes.get(hero.id))) {
            selected = choices.size();
         }

         int votes = (int)city.votes.values().stream().filter(candidate.id::equals).count();
         choices.add(new CityWire.Choice(candidate.id, candidate.name, votes));
      }

      return new CityWire.Ballot(null, RpText.tr("personage.city.election_question"), choices, selected, city.electionDeadline, 0L, "active");
   }

   private static CityWire.Ballot ballot(CityModel.Poll poll, UUID actor) {
      int[] totals = new int[poll.options.size()];

      for (int choice : poll.votes.values()) {
         if (choice >= 0 && choice < totals.length) {
            totals[choice]++;
         }
      }

      ArrayList<CityWire.Choice> choices = new ArrayList<>();

      for (int i = 0; i < totals.length; i++) {
         choices.add(new CityWire.Choice(null, poll.options.get(i), totals[i]));
      }

      return new CityWire.Ballot(poll.id, RpText.literal(poll.question), choices, poll.votes.getOrDefault(actor, -1), poll.deadline, poll.closedAt, poll.status);
   }

   record Result(RpText text, boolean error, boolean refresh) {
   }
}

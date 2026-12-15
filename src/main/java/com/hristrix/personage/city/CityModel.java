package com.hristrix.personage.city;

import com.hristrix.personage.character.Profession;
import com.hristrix.personage.character.SkillTrees;
import com.hristrix.personage.data.RpConfig;
import com.hristrix.personage.data.RpData;
import com.hristrix.personage.text.RpText;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;

public final class CityModel {

   private CityModel() {
   }

   static RpData.Hero hero(RpData data, UUID id) {
      return id == null ? null : data.heroes.values().stream().filter(hero -> id.equals(hero.id)).findFirst().orElse(null);
   }

   static String name(RpData data, UUID id) {
      RpData.Hero hero = hero(data, id);
      return hero == null ? "—" : hero.name;
   }

   static int free(RpData data, RpData.Village city) {
      return Math.max(0, SkillTrees.cityLimit(data, city) - city.members.size() - city.invitations.size());
   }

   static boolean consul(RpData.Hero actor, RpData.Village city) {
      return actor != null && city != null && actor.id.equals(city.mayor);
   }

   static RpData.Village invitation(RpData data, UUID recipient) {
      return data.villages.values().stream().filter(city -> !city.disbanded && city.invitations.contains(recipient)).findFirst().orElse(null);
   }

   static void sendInvitation(RpData data, RpData.Village city, RpData.Hero target, long now) {
      city.invitations.add(target.id);
      CityModel.Invitation entry = new CityModel.Invitation(UUID.randomUUID(), target.id, target.name, now, "pending");
      city.invitationHistory.put(entry.id, entry);
      notice(data, target.id, RpText.tr("personage.city.notice.invited", city.name, RpText.menuKey()));
      data.mark("city invitation");
   }

   public static void closeInvitation(RpData data, RpData.Village city, UUID target, String status) {
      if (city.invitations.remove(target)) {
         CityModel.Invitation entry = city.invitationHistory
            .values()
            .stream()
            .filter(row -> row.target.equals(target) && row.status.equals("pending"))
            .findFirst()
            .orElse(null);
         if (entry != null) {
            city.invitationHistory.put(entry.id, new CityModel.Invitation(entry.id, target, entry.name, entry.sent, status));
         }

         if (!status.equals("accepted") && !status.equals("declined")) {
            notice(data, target, RpText.tr("personage.city.notice.invite_expired", city.name));
         }

         data.mark("city invitation");
      }
   }

   static List<RpData.Hero> candidates(RpData data, RpData.Village city) {
      return city.members
         .stream()
         .map(id -> hero(data, id))
         .filter(hero -> hero != null && hero.primary == Profession.NOBLE && city.id.equals(hero.village) && !hero.id.equals(city.electionExcluded))
         .sorted(Comparator.comparing(hero -> hero.name, String.CASE_INSENSITIVE_ORDER))
         .toList();
   }

   static void beginElection(RpData data, RpData.Village city, UUID excluded, long now) {
      city.mayor = null;
      closeTransfer(data, city, RpText.tr("personage.city.notice.transfer_invalid"));
      city.electionExcluded = excluded;
      city.electionDeadline = now + RpConfig.get().consulElectionMillis();
      city.votes.clear();
      data.mark("city election");
      advance(data, city, now);
      if (city.electionDeadline != 0L) {
         city.members.forEach(id -> notice(data, id, RpText.tr("personage.city.notice.election_started", city.name, RpText.menuKey())));
      }
   }

   static void appoint(RpData data, RpData.Village city, UUID winner) {
      city.mayor = winner;
      city.electionDeadline = 0L;
      city.electionExcluded = null;
      city.votes.clear();
      city.transfer = null;
      city.members.forEach(id -> notice(data, id, RpText.tr("personage.city.notice.new_consul", city.name, name(data, winner))));
      trimReservations(data, city);
      data.mark("city consul");
   }

   private static void trimReservations(RpData data, RpData.Village city) {
      int maximum = Math.max(0, SkillTrees.cityLimit(data, city) - city.members.size());
      ArrayList<UUID> ranked = new ArrayList<>(city.invitations);
      Map<UUID, Long> sent = new LinkedHashMap<>();
      city.invitationHistory.values().stream().filter(row -> row.status.equals("pending")).forEach(row -> sent.put(row.target, row.sent));
      ranked.sort(Comparator.<UUID>comparingLong(id -> sent.getOrDefault(id, 0L)).thenComparing(Comparator.naturalOrder()));

      for (int i = maximum; i < ranked.size(); i++) {
         closeInvitation(data, city, ranked.get(i), "capacity");
      }
   }

   static void closeTransfer(RpData data, RpData.Village city, RpText reason) {
      if (city.transfer != null) {
         notice(data, city.transfer.from, reason);
         notice(data, city.transfer.to, reason);
         city.transfer = null;
         data.mark("city transfer");
      }
   }

   public static void leave(RpData data, RpData.Hero hero, long now) {
      RpData.Village city = data.village(hero);
      if (city != null) {
         city.members.remove(hero.id);
         city.votes.remove(hero.id);
         if (city.activePoll != null) {
            city.activePoll.votes.remove(hero.id);
         }

         city.votes.values().removeIf(hero.id::equals);
         hero.village = null;
         if (consul(hero, city)) {
            beginElection(data, city, null, now);
         } else {
            advance(data, city, now);
         }

         data.mark("city membership");
      }
   }

   static void disband(RpData data, RpData.Village city, long now) {
      if (!city.disbanded) {
         city.members.forEach(id -> {
            RpData.Hero hero = hero(data, id);
            if (hero != null) {
               hero.village = null;
            }

            notice(data, id, RpText.tr("personage.city.notice.disbanded", city.name));
         });
         List.copyOf(city.invitations).forEach(id -> closeInvitation(data, city, id, "disbanded"));
         closeTransfer(data, city, RpText.tr("personage.city.notice.transfer_disbanded"));
         if (city.activePoll != null) {
            closePoll(data, city, now, "disbanded");
         }

         city.disbanded = true;
         city.members.clear();
         city.votes.clear();
         city.mayor = null;
         city.electionDeadline = 0L;
         city.electionExcluded = null;
         data.archivedVillages.put(city.id, city);
         data.villages.remove(city.id);
         data.villagerCities.values().removeIf(city.id::equals);
         data.mark("city disbanded");
      }
   }

   static void closePoll(RpData data, RpData.Village city, long now, String status) {
      CityModel.Poll poll = city.activePoll;
      poll.status = status;
      poll.closedAt = now;
      city.pollHistory.add(poll);
      city.activePoll = null;
      data.mark("city poll");
   }

   public static void advance(RpData data, RpData.Village city, long now) {
      if (!city.disbanded) {
         if (city.activePoll != null && city.activePoll.deadline <= now) {
            closePoll(data, city, city.activePoll.deadline, "finished");
         }

         if (city.transfer != null) {
            RpData.Hero next = hero(data, city.transfer.to);
            if (city.transfer.deadline <= now
               || !city.transfer.from.equals(city.mayor)
               || next == null
               || next.primary != Profession.NOBLE
               || !city.id.equals(next.village)
               || !city.members.contains(next.id)) {
               closeTransfer(data, city, RpText.tr("personage.city.notice.transfer_expired"));
            }
         }

         if (city.mayor != null) {
            trimReservations(data, city);
         } else if (city.electionDeadline != 0L) {
            trimReservations(data, city);
            List<RpData.Hero> candidates = candidates(data, city);
            if (candidates.isEmpty()) {
               disband(data, city, now);
            } else if (candidates.size() == 1) {
               appoint(data, city, candidates.getFirst().id);
            } else if (city.electionDeadline <= now) {
               LinkedHashMap<UUID, Long> totals = new LinkedHashMap<>();

               for (RpData.Hero candidate : candidates) {
                  totals.put(candidate.id, 0L);
               }

               city.votes.forEach((voter, choice) -> {
                  if (city.members.contains(voter) && totals.containsKey(choice)) {
                     totals.merge(choice, 1L, Long::sum);
                  }
               });
               long most = totals.values().stream().mapToLong(Long::longValue).max().orElse(0L);
               if (most == 0L) {
                  disband(data, city, now);
               } else {
                  List<UUID> tied = totals.entrySet().stream().filter(entry -> entry.getValue() == most).map(Entry::getKey).toList();
                  appoint(data, city, tied.get(ThreadLocalRandom.current().nextInt(tied.size())));
               }
            }
         }
      }
   }

   static void notice(RpData data, UUID hero, RpText text) {
      data.cityNotices.computeIfAbsent(hero, ignored -> new ArrayList<>()).add(text.encode());
      data.mark("city notice");
   }

   public static void migrate(RpData data, long now) {
      HashSet<UUID> assigned = new HashSet<>();

      for (RpData.Village city : List.copyOf(data.villages.values())) {
         if (city.disbanded) {
            data.archivedVillages.put(city.id, city);
            data.villages.remove(city.id);
            data.mark("archived legacy city");
         } else {
            if (city.mayor == null && city.electionDeadline == 0L && candidates(data, city).size() > 0) {
               LinkedHashMap<UUID, UUID> oldVotes = new LinkedHashMap<>(city.votes);
               beginElection(data, city, null, now);
               if (city.electionDeadline != 0L) {
                  city.votes.putAll(oldVotes);
               }
            }

            for (UUID id : List.copyOf(city.invitations)) {
               if (city.invitationHistory.values().stream().noneMatch(entry -> entry.target.equals(id) && entry.status.equals("pending"))) {
                  CityModel.Invitation entry = new CityModel.Invitation(UUID.randomUUID(), id, name(data, id), 0L, "pending");
                  city.invitationHistory.put(entry.id, entry);
                  data.mark("legacy city invitation");
               }

               RpData.Hero target = hero(data, id);
               if (target == null || target.village != null || !assigned.add(id)) {
                  closeInvitation(data, city, id, "invalid");
               }
            }

            advance(data, city, now);
         }
      }

      for (RpData.Hero hero : data.heroes.values()) {
         if (hero.village != null && !data.villages.containsKey(hero.village)) {
            hero.village = null;
            data.mark("removed stale city membership");
         }
      }
   }

   public record Invitation(UUID id, UUID target, String name, long sent, String status) {
   }

   public static final class Poll {
      UUID id = UUID.randomUUID();
      String question;
      List<String> options;
      long deadline;
      long closedAt;
      String status = "active";
      Map<UUID, Integer> votes = new LinkedHashMap<>();
   }

   public record Transfer(UUID from, UUID to, long deadline) {
   }
}

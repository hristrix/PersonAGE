package com.example.personage;

import com.hristrix.personage.api.RpApi;
import com.hristrix.personage.api.content.CharacterClass;
import com.hristrix.personage.api.content.ContentRegistrar;
import com.hristrix.personage.api.content.PersonageContent;
import com.hristrix.personage.api.content.QuestDefinition;
import com.hristrix.personage.api.content.SkillTree;
import com.hristrix.personage.api.content.SkillTree.Path;
import com.hristrix.personage.api.content.SkillTree.Skill;
import java.util.List;
import net.minecraft.resources.Identifier;

/** The add-on described in docs/EXTENDING.md: a Ranger class with one quest. */
public final class ExampleContent implements PersonageContent {
   public static final Identifier RANGER = Identifier.fromNamespaceAndPath("example", "ranger");

   @Override
   public void register(ContentRegistrar registrar) {
      registrar.registerClass(
         CharacterClass.builder(RANGER)
            .description("class.example.ranger.description")
            .icon(Identifier.withDefaultNamespace("spyglass"))
            .stats(RpApi.Stat.AGI, RpApi.Stat.WIT)
            .skills(
               new SkillTree(
                  List.of(skill("tracking", "compass"), skill("camouflage", "fern"), skill("endurance", "bread")),
                  new Path("skill.example.hunter", path("hunter", "bow")),
                  new Path("skill.example.scout", path("scout", "spyglass"))
               )
            )
            .build()
      );
      registrar.registerQuest(
         QuestDefinition.builder(Identifier.fromNamespaceAndPath("example", "clear_the_road"), RANGER)
            .title("quest.example.clear_the_road")
            .description("quest.example.clear_the_road.description")
            .objective(Identifier.fromNamespaceAndPath("personage", "kill"), "minecraft:zombie")
            .goal(15)
            .reward(2400)
            .build()
      );
   }

   private static Skill skill(String name, String item) {
      return new Skill("skill.example." + name, Identifier.withDefaultNamespace(item));
   }

   private static List<Skill> path(String name, String item) {
      return List.of(skill(name + ".1", item), skill(name + ".2", item), skill(name + ".3", item), skill(name + ".4", item), skill(name + ".5", item));
   }
}

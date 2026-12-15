package com.hristrix.personage.content;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.hristrix.personage.RpMod;
import com.hristrix.personage.api.content.QuestDefinition;
import com.hristrix.personage.quest.QuestCatalog;
import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.util.GsonHelper;

/** Reads quests from {@code data/<namespace>/personage/quests/*.json}, on world start and on {@code /reload}. */
public final class QuestPackLoader implements ResourceManagerReloadListener {
   private static final String FOLDER = "personage/quests";
   private static final String SUFFIX = ".json";

   private QuestPackLoader() {
   }

   public static void register() {
      ResourceLoader.get(PackType.SERVER_DATA).registerReloadListener(Identifier.fromNamespaceAndPath("personage", "quests"), new QuestPackLoader());
   }

   /** A broken file is logged and skipped, so one typo does not remove the other quests. */
   @Override
   public void onResourceManagerReload(ResourceManager manager) {
      List<QuestDefinition> quests = new ArrayList<>();
      for (Map.Entry<Identifier, Resource> file : manager.listResources(FOLDER, path -> path.getPath().endsWith(SUFFIX)).entrySet()) {
         String path = file.getKey().getPath();
         Identifier id = file.getKey().withPath(path.substring(FOLDER.length() + 1, path.length() - SUFFIX.length()));
         try (Reader reader = file.getValue().openAsReader()) {
            QuestDefinition quest = parse(id, JsonParser.parseReader(reader).getAsJsonObject());
            QuestCatalog.check(quest);
            quests.add(quest);
         } catch (IOException | JsonParseException | IllegalArgumentException | IllegalStateException error) {
            RpMod.LOG.error("Skipped quest {} from {}: {}", id, file.getValue().sourcePackId(), error.getMessage());
         }
      }
      QuestCatalog.replaceDataPackQuests(quests);
      if (!quests.isEmpty()) {
         RpMod.LOG.info("Loaded {} quests from data packs", quests.size());
      }
   }

   public static QuestDefinition parse(Identifier id, JsonObject json) {
      return new QuestDefinition(
         id,
         identifier(json, "class"),
         GsonHelper.getAsString(json, "title"),
         GsonHelper.getAsString(json, "description", ""),
         identifier(json, "objective"),
         GsonHelper.getAsString(json, "detail", ""),
         GsonHelper.getAsInt(json, "goal"),
         GsonHelper.getAsInt(json, "reward"),
         GsonHelper.getAsInt(json, "min_level", 1)
      );
   }

   private static Identifier identifier(JsonObject json, String field) {
      String value = GsonHelper.getAsString(json, field);
      Identifier id = Identifier.tryParse(value);
      if (id == null) {
         throw new IllegalArgumentException("'" + field + "' is not a valid id: " + value);
      }
      return id;
   }
}

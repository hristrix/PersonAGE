package com.hristrix.personage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.fabricmc.api.EnvType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Loads every mixin target through Knot so the real Mixin transformer applies each mixin.
 * All injectors are require=1, so a stale selector or injection point throws while the target loads;
 * a plain server boot never loads most of these targets (menus, combat, rendering).
 */
class MixinApplicationTest {
   private static final String CONFIG = "personage.mixins.json";
   private static final Set<String> INJECTORS = Set.of(
      "Lorg/spongepowered/asm/mixin/injection/Inject;",
      "Lorg/spongepowered/asm/mixin/injection/Redirect;",
      "Lorg/spongepowered/asm/mixin/injection/ModifyArg;",
      "Lorg/spongepowered/asm/mixin/injection/ModifyArgs;",
      "Lorg/spongepowered/asm/mixin/injection/ModifyVariable;",
      "Lorg/spongepowered/asm/mixin/injection/ModifyConstant;",
      "Lcom/llamalad7/mixinextras/injector/ModifyExpressionValue;",
      "Lcom/llamalad7/mixinextras/injector/ModifyReturnValue;",
      "Lcom/llamalad7/mixinextras/injector/ModifyReceiver;",
      "Lcom/llamalad7/mixinextras/injector/wrapoperation/WrapOperation;",
      "Lcom/llamalad7/mixinextras/injector/v2/WrapWithCondition;",
      "Lcom/llamalad7/mixinextras/injector/WrapWithCondition;",
      "Lcom/llamalad7/mixinextras/injector/wrapmethod/WrapMethod;"
   );

   @BeforeAll
   static void bootstrap() {
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void everyMixinAppliesToItsTargets() throws Exception {
      boolean client = FabricLoader.getInstance().getEnvironmentType() == EnvType.CLIENT;
      JsonObject config = readConfig();
      String pkg = config.get("package").getAsString();
      List<String> names = new ArrayList<>(names(config, "mixins"));
      List<String> clientNames = names(config, "client");
      if (client) {
         names.addAll(clientNames);
      }

      ClassLoader loader = MixinApplicationTest.class.getClassLoader();
      List<String> failures = new ArrayList<>();
      int applied = 0;

      for (String name : names) {
         ClassNode mixin = readClass(loader, (pkg + "." + name).replace('.', '/') + ".class");
         boolean pseudo = annotation(mixin, "Lorg/spongepowered/asm/mixin/Pseudo;") != null;
         for (String target : targets(mixin)) {
            Class<?> loaded;
            try {
               loaded = Class.forName(target.replace('/', '.'), false, loader);
            } catch (ClassNotFoundException missing) {
               if (!pseudo) {
                  failures.add(name + ": target " + target + " is missing");
               }
               continue;
            } catch (Throwable error) {
               failures.add(name + " -> " + target + ": " + rootMessage(error));
               continue;
            }

            if ((mixin.access & org.objectweb.asm.Opcodes.ACC_INTERFACE) != 0) {
               Class<?> accessor = Class.forName(mixin.name.replace('/', '.'), false, loader);
               if (!accessor.isAssignableFrom(loaded)) {
                  failures.add(name + ": accessor interface not applied to " + target);
               }
            } else {
               for (MethodNode handler : mixin.methods) {
                  if (isInjector(handler) && !merged(loaded, handler.name)) {
                     failures.add(name + ": handler " + handler.name + " missing from " + target);
                  }
               }
            }
            applied++;
         }
      }

      if (!failures.isEmpty()) {
         fail(failures.size() + " mixin problem(s):\n  " + String.join("\n  ", failures));
      }
      System.out.println("[personage-test] " + (client ? "client" : "server") + ": applied " + applied + " mixin targets from " + names.size() + " mixins");
      assertTrue(applied >= names.size() - 1, "only " + applied + " mixin targets were applied");
      assertEquals(65, names(config, "mixins").size() + clientNames.size(), "configured mixin count changed");
   }

   private static boolean isInjector(MethodNode method) {
      return annotations(method.visibleAnnotations, method.invisibleAnnotations).stream().anyMatch(a -> INJECTORS.contains(a.desc));
   }

   /** Mixin renames merged handlers (e.g. handler$abc000$personage$name) but keeps the original name as the suffix. */
   private static boolean merged(Class<?> target, String handler) {
      for (Method method : target.getDeclaredMethods()) {
         if (method.getName().equals(handler) || method.getName().endsWith("$" + handler)) {
            return true;
         }
      }
      return false;
   }

   private static List<String> targets(ClassNode mixin) {
      AnnotationNode annotation = annotation(mixin, "Lorg/spongepowered/asm/mixin/Mixin;");
      List<String> result = new ArrayList<>();
      if (annotation == null || annotation.values == null) {
         return result;
      }
      for (int i = 0; i < annotation.values.size(); i += 2) {
         Object key = annotation.values.get(i);
         Object value = annotation.values.get(i + 1);
         if ("value".equals(key)) {
            for (Object type : (List<?>)value) {
               result.add(((Type)type).getInternalName());
            }
         } else if ("targets".equals(key)) {
            for (Object target : (List<?>)value) {
               result.add(target.toString().replace('.', '/'));
            }
         }
      }
      return result;
   }

   private static AnnotationNode annotation(ClassNode node, String desc) {
      return annotations(node.visibleAnnotations, node.invisibleAnnotations).stream().filter(a -> a.desc.equals(desc)).findFirst().orElse(null);
   }

   private static List<AnnotationNode> annotations(List<AnnotationNode> visible, List<AnnotationNode> invisible) {
      List<AnnotationNode> all = new ArrayList<>();
      if (visible != null) {
         all.addAll(visible);
      }
      if (invisible != null) {
         all.addAll(invisible);
      }
      return all;
   }

   private static ClassNode readClass(ClassLoader loader, String resource) throws IOException {
      try (InputStream in = loader.getResourceAsStream(resource)) {
         if (in == null) {
            throw new IOException("Mixin class not found: " + resource);
         }
         ClassNode node = new ClassNode();
         new ClassReader(in).accept(node, ClassReader.SKIP_CODE);
         return node;
      }
   }

   private static JsonObject readConfig() throws IOException {
      try (InputStream in = MixinApplicationTest.class.getClassLoader().getResourceAsStream(CONFIG)) {
         if (in == null) {
            throw new IOException(CONFIG + " not on classpath");
         }
         return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
      }
   }

   private static List<String> names(JsonObject config, String key) {
      List<String> names = new ArrayList<>();
      if (config.has(key)) {
         for (JsonElement element : config.getAsJsonArray(key)) {
            names.add(element.getAsString());
         }
      }
      return names;
   }

   private static String rootMessage(Throwable error) {
      StringBuilder message = new StringBuilder(error.toString());
      Throwable cause = error.getCause();
      while (cause != null) {
         message.append(" <- ").append(cause);
         cause = cause.getCause();
      }
      return message + " " + Arrays.toString(Arrays.copyOf(error.getStackTrace(), Math.min(3, error.getStackTrace().length)));
   }
}

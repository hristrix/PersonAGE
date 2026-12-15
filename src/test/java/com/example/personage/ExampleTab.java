package com.example.personage;

import com.hristrix.personage.api.client.MenuRegistrar;
import com.hristrix.personage.api.client.MenuTab;
import com.hristrix.personage.api.client.PersonageClientContent;
import com.hristrix.personage.api.client.TabCanvas;
import com.hristrix.personage.api.client.TabCanvas.Tone;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** The menu tab described in docs/EXTENDING.md. */
public final class ExampleTab implements PersonageClientContent, MenuTab {
   private int clicks;

   @Override
   public void register(MenuRegistrar registrar) {
      registrar.registerTab(this);
   }

   @Override
   public Identifier id() {
      return Identifier.fromNamespaceAndPath("example", "notes");
   }

   @Override
   public Component title() {
      return Component.translatable("tab.example.notes");
   }

   @Override
   public Item icon() {
      return Items.PAPER;
   }

   /** Its name is the translation key {@code key.example.notes}. */
   @Override
   public boolean keyBinding() {
      return true;
   }

   @Override
   public void build(TabCanvas canvas) {
      canvas.text(0, 0, canvas.width(), this.title(), Tone.HEADING);
      canvas.card(0, 14, canvas.width(), 40);
      canvas.text(6, 20, canvas.width() - 12, () -> Component.translatable("tab.example.notes.clicks", this.clicks), Tone.NORMAL);
      canvas.button(6, 32, 100, 16, Component.translatable("tab.example.notes.add"), () -> {
         this.clicks++;
         canvas.rebuild();
      });
   }
}

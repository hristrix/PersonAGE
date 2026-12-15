package com.hristrix.personage.client.ui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;
import net.minecraft.util.StringUtil;

/**
 * EditBox lost setFilter in 26.3. This restores the 1.9.2 numeric filters ("[0-9]{0,N}"): an edit is
 * rejected as a whole when the resulting value would not be N or fewer ASCII digits, and the responder
 * never sees an invalid value. Typing, pasting and replacing a selection all go through insertText.
 */
public final class NumericEditBox extends EditBox {
   private static final int VANILLA_MAX_LENGTH = 32;
   private int maxDigits = -1;
   private int maxLength = VANILLA_MAX_LENGTH;

   public NumericEditBox(Font font, int x, int y, int width, int height, Component label) {
      super(font, x, y, width, height, label);
   }

   /** Accept only values of at most {@code digits} ASCII digits; a negative value lifts the restriction. */
   public void setMaxDigits(int digits) {
      this.maxDigits = digits;
   }

   @Override
   public void setMaxLength(int length) {
      this.maxLength = length;
      super.setMaxLength(length);
   }

   @Override
   public void insertText(String text) {
      if (this.maxDigits < 0) {
         super.insertText(text);
         return;
      }

      // Mirror EditBox.insertText: the selection is replaced and the insertion is truncated to fit maxLength.
      // Only the resulting length and character set matter for "[0-9]{0,N}", so where the selection sits is irrelevant.
      int kept = this.getValue().length() - this.getHighlighted().length();
      String filtered = StringUtil.filterText(text);
      String inserted = filtered.substring(0, Math.min(filtered.length(), Math.max(0, this.maxLength - kept)));
      if (digits(inserted) && kept + inserted.length() <= this.maxDigits) {
         super.insertText(text);
      }
   }

   @Override
   public void setValue(String value) {
      if (this.maxDigits < 0 || digits(value) && value.length() <= this.maxDigits) {
         super.setValue(value);
      }
   }

   private static boolean digits(String value) {
      for (int i = 0; i < value.length(); i++) {
         char c = value.charAt(i);
         if (c < '0' || c > '9') {
            return false;
         }
      }
      return true;
   }
}

package flaxbeard.immersivepetroleum.common.projector;

import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;

public final class ProjectorText {
   public static final int MAX_BYTES = 128;

   private ProjectorText() {
   }

   public static boolean valid(String name) {
      if (name != null && name.length() <= 128) {
         for (int i = 0; i < name.length(); i++) {
            if (Character.isISOControl(name.charAt(i))) {
               return false;
            }
         }

         try {
            return StandardCharsets.UTF_8
                  .newEncoder()
                  .onMalformedInput(CodingErrorAction.REPORT)
                  .onUnmappableCharacter(CodingErrorAction.REPORT)
                  .encode(CharBuffer.wrap(name))
                  .remaining()
               <= 128;
         } catch (CharacterCodingException var2) {
            return false;
         }
      } else {
         return false;
      }
   }

   public static String decode(byte[] bytes, int length) {
      if (bytes != null && length >= 0 && length <= 128 && length <= bytes.length) {
         try {
            String text = StandardCharsets.UTF_8
               .newDecoder()
               .onMalformedInput(CodingErrorAction.REPORT)
               .onUnmappableCharacter(CodingErrorAction.REPORT)
               .decode(ByteBuffer.wrap(bytes, 0, length))
               .toString();
            if (!valid(text)) {
               throw new IllegalArgumentException("invalid projector text");
            } else {
               return text;
            }
         } catch (CharacterCodingException var3) {
            throw new IllegalArgumentException("malformed projector UTF-8", var3);
         }
      } else {
         throw new IllegalArgumentException("projector text size");
      }
   }
}

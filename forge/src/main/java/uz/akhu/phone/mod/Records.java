package uz.akhu.phone.mod;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.TypeAdapter;
import com.google.gson.TypeAdapterFactory;
import com.google.gson.reflect.TypeToken;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.Arrays;

/** Gson 2.8.0 of the game knows no records: it skips their constructors, which fill in what the server left out. */
final class Records implements TypeAdapterFactory {
   static final Gson GSON = new GsonBuilder().registerTypeAdapterFactory(new Records()).create();

   @Override
   public <T> TypeAdapter<T> create(Gson gson, TypeToken<T> type) {
      Class<?> c = type.getRawType();
      // In the finished Java 8 jar a record is a class under a stand-in for Record.
      if (c.getSuperclass() == null || !c.getSuperclass().getSimpleName().endsWith("Record")) {
         return null;
      }

      Field[] fields = Arrays.stream(c.getDeclaredFields()).filter(f -> !Modifier.isStatic(f.getModifiers()) && !f.isSynthetic()).toArray(Field[]::new);
      Class<?>[] kinds = Arrays.stream(fields).map(Field::getType).toArray(Class<?>[]::new);
      TypeAdapter<T> plain = gson.getDelegateAdapter(this, type);
      try {
         @SuppressWarnings("unchecked")
         Constructor<T> make = (Constructor<T>)c.getDeclaredConstructor(kinds);
         make.setAccessible(true);
         for (Field f : fields) {
            f.setAccessible(true);
         }

         return new TypeAdapter<T>() {
            @Override
            public void write(JsonWriter out, T value) throws IOException {
               plain.write(out, value);
            }

            @Override
            public T read(JsonReader in) throws IOException {
               T raw = plain.read(in);
               if (raw == null) {
                  return null;
               }

               try {
                  Object[] all = new Object[fields.length];
                  for (int i = 0; i < all.length; i++) {
                     all[i] = fields[i].get(raw);
                  }

                  return make.newInstance(all);
               } catch (ReflectiveOperationException e) {
                  throw new IOException(e);
               }
            }
         };
      } catch (NoSuchMethodException e) {
         throw new IllegalStateException(c.getName(), e);
      }
   }
}

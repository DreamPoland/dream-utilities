/*
 * Copyright (c) 2026 DreamCode
 *
 * Permission is hereby granted, free of charge, to any person obtaining a copy
 * of this software and associated documentation files (the "Software"), to deal
 * in the Software without restriction, including without limitation the rights
 * to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
 * copies of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be included in all
 * copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
 * IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
 * FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
 * AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
 * LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
 * OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package cc.dreamcode.utilities.bukkit.nbt;

import cc.dreamcode.utilities.builder.MapBuilder;
import lombok.NonNull;
import lombok.SneakyThrows;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.Plugin;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public class ItemNbtNewer implements ItemNbt {

    @Override
    public Map<String, String> getValues(@NonNull Plugin plugin, @NonNull ItemStack itemStack) {
        return this.getValues(itemStack, plugin);
    }

    @Override
    public Map<String, String> getValues(@NonNull ItemStack itemStack) {
        return this.getValues(itemStack, null);
    }

    @Override
    @SneakyThrows
    public Optional<String> getValue(@NonNull Plugin plugin, @NonNull ItemStack itemStack, @NonNull String key) {
        final Object container = getContainer(itemStack);
        if (container == null) {
            return Optional.empty();
        }

        try {
            final Object namespacedKey = Reflection.NAMESPACED_KEY_CONSTRUCTOR.newInstance(plugin, normalizeKey(key));
            final String value = readStringValue(container, namespacedKey);
            if (value != null && !value.isEmpty()) {
                return Optional.of(value);
            }
        }
        catch (Exception ignored) {
        }

        return Optional.empty();
    }

    @Override
    @SneakyThrows
    public Optional<String> getValue(@NonNull ItemStack itemStack, @NonNull String key) {
        final Object container = getContainer(itemStack);
        if (container == null) {
            return Optional.empty();
        }

        final Set<?> keys = (Set<?>) Reflection.CONTAINER_GET_KEYS_METHOD.invoke(container);
        if (keys == null || keys.isEmpty()) {
            return Optional.empty();
        }

        final String normalizedKey = normalizeKey(key);
        for (Object namespacedKey : keys) {
            final String keyName = (String) Reflection.NAMESPACED_KEY_GET_KEY_METHOD.invoke(namespacedKey);
            if (keyName != null && (keyName.equalsIgnoreCase(key) || keyName.equalsIgnoreCase(normalizedKey))) {
                final String value = readStringValue(container, namespacedKey);
                if (value != null && !value.isEmpty()) {
                    return Optional.of(value);
                }
            }
        }

        return Optional.empty();
    }

    @Override
    @SneakyThrows
    public ItemStack setValue(@NonNull Plugin plugin, @NonNull ItemStack itemStack, @NonNull String key, @NonNull String value) {
        final ItemMeta itemMeta = itemStack.getItemMeta();
        if (itemMeta == null) {
            return itemStack;
        }

        final Object container = Reflection.GET_PERSISTENT_DATA_CONTAINER_METHOD.invoke(itemMeta);
        if (container == null) {
            return itemStack;
        }

        final Object namespacedKey = Reflection.NAMESPACED_KEY_CONSTRUCTOR.newInstance(plugin, normalizeKey(key));
        Reflection.CONTAINER_SET_METHOD.invoke(container, namespacedKey, Reflection.STRING_DATA_TYPE, value);

        itemStack.setItemMeta(itemMeta);
        return itemStack;
    }

    @SneakyThrows
    private Map<String, String> getValues(@NonNull ItemStack itemStack, Plugin plugin) {
        final MapBuilder<String, String> mapBuilder = new MapBuilder<>();
        final Object container = getContainer(itemStack);
        if (container == null) {
            return mapBuilder.build();
        }

        final Set<?> keys = (Set<?>) Reflection.CONTAINER_GET_KEYS_METHOD.invoke(container);
        if (keys == null || keys.isEmpty()) {
            return mapBuilder.build();
        }

        final String pluginNamespace = plugin != null ? resolvePluginNamespace(plugin) : null;
        for (Object namespacedKey : keys) {
            if (pluginNamespace != null) {
                final String namespace = (String) Reflection.NAMESPACED_KEY_GET_NAMESPACE_METHOD.invoke(namespacedKey);
                if (!pluginNamespace.equals(namespace)) {
                    continue;
                }
            }

            final String keyName = (String) Reflection.NAMESPACED_KEY_GET_KEY_METHOD.invoke(namespacedKey);
            final String value = readStringValue(container, namespacedKey);
            if (keyName != null && value != null) {
                mapBuilder.put(keyName, value);
            }
        }

        return mapBuilder.build();
    }

    @SneakyThrows
    private static Object getContainer(@NonNull ItemStack itemStack) {
        final ItemMeta itemMeta = itemStack.getItemMeta();
        if (itemMeta == null) {
            return null;
        }
        return Reflection.GET_PERSISTENT_DATA_CONTAINER_METHOD.invoke(itemMeta);
    }

    static String normalizeKey(@NonNull String key) {
        final String lower = key.toLowerCase(Locale.ROOT);
        final StringBuilder sanitized = new StringBuilder(lower.length());
        for (int i = 0; i < lower.length(); i++) {
            final char ch = lower.charAt(i);
            if ((ch >= 'a' && ch <= 'z')
                    || (ch >= '0' && ch <= '9')
                    || ch == '_'
                    || ch == '-'
                    || ch == '.'
                    || ch == '/') {
                sanitized.append(ch);
            }
            else {
                sanitized.append('_');
            }
        }
        return sanitized.isEmpty() ? "_" : sanitized.toString();
    }

    private static String resolvePluginNamespace(@NonNull Plugin plugin) {
        try {
            final Object probe = Reflection.NAMESPACED_KEY_CONSTRUCTOR.newInstance(plugin, "k");
            final Object namespace = Reflection.NAMESPACED_KEY_GET_NAMESPACE_METHOD.invoke(probe);
            if (namespace instanceof String ns && !ns.isEmpty()) {
                return ns;
            }
        }
        catch (Exception ignored) {
        }
        return plugin.getName().toLowerCase(Locale.ROOT);
    }

    private static String readStringValue(@NonNull Object container, @NonNull Object namespacedKey) {
        try {
            if (Reflection.CONTAINER_HAS_METHOD != null) {
                final Object has = Reflection.CONTAINER_HAS_METHOD.invoke(container, namespacedKey, Reflection.STRING_DATA_TYPE);
                if (!(has instanceof Boolean present) || !present) {
                    return null;
                }
            }
            final Object value = Reflection.CONTAINER_GET_METHOD.invoke(container, namespacedKey, Reflection.STRING_DATA_TYPE);
            return value instanceof String str ? str : null;
        }
        catch (Exception ignored) {
            return null;
        }
    }

    private static final class Reflection {
        private static final Class<?> NAMESPACED_KEY_CLASS;
        private static final Class<?> PERSISTENT_DATA_CONTAINER_CLASS;
        private static final Class<?> PERSISTENT_DATA_TYPE_CLASS;
        private static final Object STRING_DATA_TYPE;
        private static final Constructor<?> NAMESPACED_KEY_CONSTRUCTOR;
        private static final Method GET_PERSISTENT_DATA_CONTAINER_METHOD;
        private static final Method CONTAINER_GET_KEYS_METHOD;
        private static final Method CONTAINER_HAS_METHOD;
        private static final Method CONTAINER_GET_METHOD;
        private static final Method CONTAINER_SET_METHOD;
        private static final Method NAMESPACED_KEY_GET_NAMESPACE_METHOD;
        private static final Method NAMESPACED_KEY_GET_KEY_METHOD;

        static {
            try {
                NAMESPACED_KEY_CLASS = Class.forName("org.bukkit.NamespacedKey");
                PERSISTENT_DATA_CONTAINER_CLASS = Class.forName("org.bukkit.persistence.PersistentDataContainer");
                PERSISTENT_DATA_TYPE_CLASS = Class.forName("org.bukkit.persistence.PersistentDataType");
                STRING_DATA_TYPE = PERSISTENT_DATA_TYPE_CLASS.getField("STRING").get(null);
                NAMESPACED_KEY_CONSTRUCTOR = NAMESPACED_KEY_CLASS.getConstructor(Plugin.class, String.class);

                GET_PERSISTENT_DATA_CONTAINER_METHOD = ItemMeta.class.getMethod("getPersistentDataContainer");
                CONTAINER_GET_KEYS_METHOD = PERSISTENT_DATA_CONTAINER_CLASS.getMethod("getKeys");
                Method hasMethod = null;
                try {
                    hasMethod = PERSISTENT_DATA_CONTAINER_CLASS.getMethod("has", NAMESPACED_KEY_CLASS, PERSISTENT_DATA_TYPE_CLASS);
                }
                catch (NoSuchMethodException ignored) {
                }
                CONTAINER_HAS_METHOD = hasMethod;
                CONTAINER_GET_METHOD = PERSISTENT_DATA_CONTAINER_CLASS.getMethod("get", NAMESPACED_KEY_CLASS, PERSISTENT_DATA_TYPE_CLASS);
                CONTAINER_SET_METHOD = PERSISTENT_DATA_CONTAINER_CLASS.getMethod("set", NAMESPACED_KEY_CLASS, PERSISTENT_DATA_TYPE_CLASS, Object.class);
                NAMESPACED_KEY_GET_NAMESPACE_METHOD = NAMESPACED_KEY_CLASS.getMethod("getNamespace");
                NAMESPACED_KEY_GET_KEY_METHOD = NAMESPACED_KEY_CLASS.getMethod("getKey");
            }
            catch (Exception e) {
                throw new RuntimeException("Failed to initialize ItemNbtNewer reflection", e);
            }
        }
    }
}

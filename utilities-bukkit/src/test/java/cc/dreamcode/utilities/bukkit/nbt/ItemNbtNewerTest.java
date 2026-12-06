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

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ItemNbtNewerTest {

    @AfterEach
    void tearDown() {
        ItemNbtUtil.setPlugin(null);
    }

    @Test
    void testNormalizeKey() {
        assertEquals("custom_key", ItemNbtNewer.normalizeKey("Custom:Key"));
        assertEquals("a-b.c/1_2", ItemNbtNewer.normalizeKey("A-b.c/1_2"));
        assertEquals("hello_world", ItemNbtNewer.normalizeKey("Hello World"));
        assertEquals("_", ItemNbtNewer.normalizeKey(""));
    }

    @Test
    void testSetAndGetWithNormalizedKeyAndNonStringTags() {
        Plugin pluginA = mockPlugin("PluginA");
        Plugin pluginB = mockPlugin("PluginB");
        Map<NamespacedKey, Object> storage = new HashMap<>();
        storage.put(new NamespacedKey(pluginA, "int_tag"), 42);
        storage.put(new NamespacedKey(pluginB, "other_tag"), "from-b");

        ItemStack itemStack = mockItemWithPdc(storage);
        ItemNbtNewer itemNbt = new ItemNbtNewer();

        itemNbt.setValue(pluginA, itemStack, "My:CustomKey", "val1");

        assertEquals(Optional.of("val1"), itemNbt.getValue(pluginA, itemStack, "My:CustomKey"));
        assertEquals(Optional.of("val1"), itemNbt.getValue(pluginA, itemStack, "my_customkey"));
        assertEquals(Optional.of("val1"), itemNbt.getValue(itemStack, "My:CustomKey"));
        assertEquals(Optional.empty(), itemNbt.getValue(pluginA, itemStack, "int_tag"));
        assertEquals(Optional.empty(), itemNbt.getValue(pluginA, itemStack, "other_tag"));

        assertEquals(Map.of("my_customkey", "val1"), itemNbt.getValues(pluginA, itemStack));
        assertEquals(Map.of("my_customkey", "val1", "other_tag", "from-b"), itemNbt.getValues(itemStack));
    }

    @Test
    void testItemNbtDefaultGetValueCaseInsensitiveAndNullSafe() {
        Plugin plugin = mockPlugin("TestPlugin");
        ItemStack itemStack = mock(ItemStack.class);
        Map<String, String> values = new HashMap<>();
        values.put(null, "ignored");
        values.put("nullVal", null);
        values.put("emptyVal", "");
        values.put("MixedKey", "found");

        ItemNbt stub = new ItemNbt() {
            @Override
            public Map<String, String> getValues(Plugin p, ItemStack item) {
                return values;
            }

            @Override
            public Map<String, String> getValues(ItemStack item) {
                return values;
            }

            @Override
            public ItemStack setValue(Plugin p, ItemStack item, String key, String value) {
                return item;
            }
        };

        assertEquals(Optional.of("found"), stub.getValue(plugin, itemStack, "mixedkey"));
        assertEquals(Optional.of("found"), stub.getValue(itemStack, "MIXEDKEY"));
        assertEquals(Optional.empty(), stub.getValue(itemStack, "nullVal"));
        assertEquals(Optional.empty(), stub.getValue(itemStack, "emptyVal"));
    }

    @Test
    void testItemNbtUtilUsesPdcWithoutRunningServer() {
        Plugin plugin = mockPlugin("TestPlugin");
        Map<NamespacedKey, Object> storage = new HashMap<>();
        ItemStack itemStack = mockItemWithPdc(storage);

        ItemNbtUtil.setPlugin(plugin);
        ItemNbtUtil.setValue(itemStack, "TestKey", "value");

        assertEquals(Optional.of("value"), ItemNbtUtil.getValueByPlugin(itemStack, "testkey"));
        assertTrue(ItemNbtUtil.getValue(itemStack, "TESTKEY").isPresent());
    }

    private static Plugin mockPlugin(String name) {
        Plugin plugin = mock(Plugin.class);
        when(plugin.getName()).thenReturn(name);
        return plugin;
    }

    @SuppressWarnings("unchecked")
    private static ItemStack mockItemWithPdc(Map<NamespacedKey, Object> storage) {
        PersistentDataContainer pdc = mock(PersistentDataContainer.class);
        when(pdc.getKeys()).thenAnswer(inv -> storage.keySet());
        when(pdc.has(any(NamespacedKey.class), any(PersistentDataType.class))).thenAnswer(inv -> {
            NamespacedKey key = inv.getArgument(0);
            PersistentDataType<?, ?> type = inv.getArgument(1);
            Object val = storage.get(key);
            return val != null && type.getComplexType().isInstance(val);
        });
        when(pdc.get(any(NamespacedKey.class), any(PersistentDataType.class))).thenAnswer(inv -> {
            NamespacedKey key = inv.getArgument(0);
            PersistentDataType<?, ?> type = inv.getArgument(1);
            Object val = storage.get(key);
            if (val == null) {
                return null;
            }
            if (!type.getComplexType().isInstance(val)) {
                throw new IllegalArgumentException("Incompatible PersistentDataType for " + key);
            }
            return val;
        });
        doAnswer(inv -> {
            storage.put(inv.getArgument(0), inv.getArgument(2));
            return null;
        }).when(pdc).set(any(NamespacedKey.class), any(PersistentDataType.class), any());

        ItemMeta itemMeta = mock(ItemMeta.class);
        when(itemMeta.getPersistentDataContainer()).thenReturn(pdc);

        ItemStack itemStack = mock(ItemStack.class);
        when(itemStack.getItemMeta()).thenReturn(itemMeta);
        return itemStack;
    }
}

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
package cc.dreamcode.utilities.bukkit;

import org.bukkit.Bukkit;
import org.bukkit.Server;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

class VersionUtilTest {

    @Test
    void testVersionUtilClassExists() {
        assertNotNull(VersionUtil.class);
    }

    @Test
    void testFoliaCheck() {
        assertFalse(VersionUtil.isFolia());
    }

    @Test
    void testMinecraftVersionMethods() {
        assertNotNull(VersionUtil.getMinecraftVersion());
    }

    @Test
    void testVersionParsingWithSuffixesAndCalVer() {
        Server server = mock(Server.class);
        try (MockedStatic<Bukkit> bukkit = mockStatic(Bukkit.class)) {
            bukkit.when(Bukkit::getServer).thenReturn(server);

            when(server.getMinecraftVersion()).thenReturn("26.1-snapshot-1");
            assertEquals("26.1", VersionUtil.getMinecraftVersion());
            assertEquals(Optional.of(26), VersionUtil.getVersion());
            assertTrue(VersionUtil.isSupported(14));

            when(server.getMinecraftVersion()).thenReturn("1.21-pre1");
            assertEquals("1.21", VersionUtil.getMinecraftVersion());
            assertEquals(Optional.of(21), VersionUtil.getVersion());

            when(server.getMinecraftVersion()).thenReturn(null);
            bukkit.when(Bukkit::getBukkitVersion).thenReturn("1.20.6");
            assertEquals("1.20.6", VersionUtil.getMinecraftVersion());
            assertEquals(Optional.of(20), VersionUtil.getVersion());
        }
    }
}

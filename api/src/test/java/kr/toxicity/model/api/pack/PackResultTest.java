/*
 * This source file is part of BetterModel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md file for full license text.
 */

package kr.toxicity.model.api.pack;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.junit.jupiter.api.Assertions.*;

class PackResultTest {

    private static PackResult pack(String... pathsAndContents) {
        var result = new PackResult(null, null);
        for (int i = 0; i < pathsAndContents.length; i += 2) {
            result.set(null, new PackByte(new PackPath(pathsAndContents[i]), pathsAndContents[i + 1].getBytes(StandardCharsets.UTF_8)));
        }
        return result;
    }

    @Test
    void renamedFileChangesTheHash() {
        // Renaming a bone (jaw -> hi_jaw) renames its item definition but keeps its content. The zip
        // generator only rewrites build.zip when this hash changes, so a stale pack would be served.
        var before = pack("assets/bettermodel/items/c/goblin_hi_head.json", "{\"a\":1}",
                "assets/bettermodel/items/c/goblin_jaw.json", "{\"b\":2}");
        var after = pack("assets/bettermodel/items/c/goblin_hi_head.json", "{\"a\":1}",
                "assets/bettermodel/items/c/goblin_hi_jaw.json", "{\"b\":2}");
        assertNotEquals(before.hash(), after.hash());
    }

    @Test
    void sameFilesGiveTheSameHash() {
        assertEquals(pack("a.json", "1", "b.json", "2").hash(), pack("b.json", "2", "a.json", "1").hash());
    }

    @Test
    void movingBytesBetweenPathAndContentChangesTheHash() {
        assertNotEquals(pack("ab", "c").hash(), pack("a", "bc").hash());
    }
}

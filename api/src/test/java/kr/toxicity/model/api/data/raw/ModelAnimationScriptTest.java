/*
 * This source file is part of BetterModel.
 * Copyright (c) 2026 toxicity188
 * Licensed under the MIT License.
 * See LICENSE.md file for full license text.
 */

package kr.toxicity.model.api.data.raw;

import kr.toxicity.model.api.BetterModel;
import kr.toxicity.model.api.BetterModelConfig;
import kr.toxicity.model.api.BetterModelPlatform;
import kr.toxicity.model.api.data.ModelAsset;
import kr.toxicity.model.api.manager.ModelManager;
import kr.toxicity.model.api.manager.ScriptManager;
import kr.toxicity.model.api.script.AnimationScript;
import kr.toxicity.model.api.script.TimeScript;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Effects keyframes become animation scripts: Blockbench sound keyframes run the {@code sound}
 * script, and keyframes sharing a frame (frame 0 included) all run instead of one replacing the other.
 */
class ModelAnimationScriptTest {

    private static final byte[] MODEL = """
        {"meta":{"format_version":"4.0"},"resolution":{"width":16,"height":16},
         "elements":[],"outliner":[],"textures":[],
         "animations":[{"name":"roar","loop":"once","uuid":"a","length":2,"animators":{"effects":{
           "type":"effect","keyframes":[
             {"channel":"sound","time":0,"data_points":[{"effect":" minecraft:entity.ravager.roar ","file":""}]},
             {"channel":"timeline","time":0,"data_points":[{"script":"signal:start"}]},
             {"channel":"sound","time":1,"data_points":[{"effect":"dungeons:ogre.step;volume=2"},{"effect":"minecraft:block.stone.break"}]},
             {"channel":"sound","time":1.5,"data_points":[{"effect":"","file":"sounds/x.ogg"}]},
             {"channel":"timeline","time":2,"data_points":[{"script":"signal:end"}]}
           ]}}}]}
        """.getBytes(StandardCharsets.UTF_8);

    /** Script lines in the order they ran. */
    private final List<String> ran = new ArrayList<>();

    @BeforeEach
    void registerPlatform() {
        var models = proxy(ModelManager.class, (instance, method, args) -> null);
        var scripts = proxy(ScriptManager.class, (instance, method, args) -> {
            if (!method.getName().equals("build")) return null;
            var line = (String) args[0];
            return AnimationScript.of(_ -> ran.add(line));
        });
        var config = proxy(BetterModelConfig.class, (instance, method, args) -> switch (method.getName()) {
            case "enableStrictLoading" -> false;
            case "lerpFrameTime" -> 5;
            default -> null;
        });
        BetterModel.register(proxy(BetterModelPlatform.class, (instance, method, args) -> switch (method.getName()) {
            case "manager" -> args[0] == ScriptManager.class ? scripts : models;
            case "config" -> config;
            default -> null;
        }));
    }

    @Test
    void soundKeyframesAndSameFrameKeyframesAllRun() {
        var result = ModelAsset.of("ogre", MODEL).toResult();
        assertTrue(result.errors().isEmpty(), () -> "errors: " + result.errors());
        var script = result.blueprint().animations().get("roar").script();
        assertNotNull(script);

        var frames = new ArrayList<List<String>>();
        var times = new ArrayList<Float>();
        var at = 0F;
        for (TimeScript timeScript : script.scripts()) {
            at += timeScript.time(); // stored as the gap since the previous entry
            times.add(at);
            ran.clear();
            timeScript.accept(null);
            frames.add(List.copyOf(ran));
        }

        // 1.5 s has only a blank sound: nothing to run, so no entry.
        assertEquals(3, frames.size(), () -> "frames " + times + ": " + frames);
        assertEquals(0F, times.get(0), 0.001F);
        assertEquals(List.of("sound{id=minecraft:entity.ravager.roar}", "signal:start"), frames.get(0));
        assertEquals(1F, times.get(1), 0.001F);
        assertEquals(List.of("sound{id=dungeons:ogre.step;volume=2}", "sound{id=minecraft:block.stone.break}"), frames.get(1));
        assertEquals(2F, times.get(2), 0.001F);
        assertEquals(List.of("signal:end"), frames.get(2));
    }

    @SuppressWarnings("unchecked")
    private static <T> T proxy(Class<T> type, java.lang.reflect.InvocationHandler handler) {
        return (T) Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, handler);
    }
}

package com.example.funnychicken;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.Random;

public class FunnyChickenMod implements ModInitializer {
    private static final Random RNG = new Random();

    private static final String[] USE_QUOTES = {
        "Я тебе не такси, но лети!",
        "Руки убрал, я на больничном!",
        "Раньше я была динозавром, между прочим.",
        "Платите налог на яйца!",
        "Это ЧП. Куриное Происшествие."
    };

    private static final String[] HIT_QUOTES = {
        "ЗА ЧТО?!",
        "Я позвоню в куриный профсоюз!",
        "Ты ударил курицу. Курица этого не забудет.",
        "КО-КО-КОНЕЦ ТВОЕЙ РЕПУТАЦИИ!"
    };

    private static ItemStack randomGift() {
        int roll = RNG.nextInt(100);
        if (roll < 5)  return new ItemStack(Items.DIAMOND);
        if (roll < 30) return new ItemStack(Items.EGG);
        if (roll < 55) return new ItemStack(Items.DIRT, 1 + RNG.nextInt(5));
        if (roll < 75) return new ItemStack(Items.ROTTEN_FLESH);
        if (roll < 90) return new ItemStack(Items.POISONOUS_POTATO);
        return new ItemStack(Items.COOKED_CHICKEN);
    }

    @Override
    public void onInitialize() {
        System.out.println("[FunnyChicken] мод загружен!");

        // ПКМ по курице
        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (level.isClientSide() || hand != InteractionHand.MAIN_HAND
                    || !(entity instanceof Chicken chicken)) {
                return InteractionResult.PASS;
            }
            player.displayClientMessage(Component.literal("<Курица> "
                    + USE_QUOTES[RNG.nextInt(USE_QUOTES.length)]), false);
            player.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 40, 12));
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 400, 0));
            chicken.spawnAtLocation(randomGift());
            return InteractionResult.SUCCESS;
        });

        // ЛКМ по курице
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!level.isClientSide() && entity instanceof Chicken chicken) {
                player.displayClientMessage(Component.literal("<Курица> "
                        + HIT_QUOTES[RNG.nextInt(HIT_QUOTES.length)]), false);
                chicken.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 200, 6));
                chicken.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0));
            }
            return InteractionResult.PASS;
        });
    }
}

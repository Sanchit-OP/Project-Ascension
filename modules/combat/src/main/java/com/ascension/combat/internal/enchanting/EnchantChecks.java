package com.ascension.combat.internal.enchanting;

import com.ascension.combat.internal.CombatAttributes;
import com.ascension.combat.internal.enchanting.library.EnchantmentLibraryBlockEntity;
import com.ascension.combat.internal.enchanting.library.LibraryContent;
import com.ascension.combat.internal.enchanting.library.LibraryMenu;
import com.ascension.combat.internal.enchanting.library.StoredExperience;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;

/**
 * The enchantments of 2026-12-26 on a dedicated server, as part of the damage checks: what can be asked within one tick. Ricochet, Gravity Shot, Mirror,
 * Shield Rush, Hunter's Sight and Grapple need flight, a raised shield or a client, and Shared Burden a team: those are looked at in a game.
 */
public final class EnchantChecks {

    private static ServerLevel level;
    private static ServerPlayer player;
    private static BiConsumer<String, Boolean> expect;

    private EnchantChecks() {
    }

    public static void run(ServerLevel in, ServerPlayer standIn, BiConsumer<String, Boolean> expectation) {
        level = in;
        player = standIn;
        expect = expectation;
        Vec3 home = player.position();
        try {
            compatibility();
            bloodPrice();
            frostbite();
            meteorBoots();
            gilded();
            digging();
            emberWalk();
            hiddenSeams();
            magicRoute();
            keptExperience();
            spareBooks();
            booksAreNoMint();
        } finally {
            for (EquipmentSlot slot : EquipmentSlot.values()) {
                if (slot != EquipmentSlot.BODY) {
                    player.setItemSlot(slot, ItemStack.EMPTY);
                }
            }
            player.setHealth(player.getMaxHealth());
            player.moveTo(home);
            level = null;
            player = null;
            expect = null;
        }
    }

    private static Holder<Enchantment> holder(ResourceKey<Enchantment> key) {
        return level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
    }

    private static ItemStack with(Item item, ResourceKey<Enchantment> key, int howMuch) {
        ItemStack stack = new ItemStack(item);
        stack.enchant(holder(key), howMuch);
        return stack;
    }

    private static Mob mob(EntityType<? extends Mob> type, double away) {
        Mob mob = type.create(level);
        mob.moveTo(player.getX() + away, player.getY(), player.getZ());
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        mob.setHealth(mob.getMaxHealth());
        level.addFreshEntity(mob);
        return mob;
    }

    private static float struck(LivingEntity target, float amount) {
        target.invulnerableTime = 0;
        float before = target.getHealth();
        target.hurt(level.damageSources().playerAttack(player), amount);
        return before - target.getHealth();
    }

    private static boolean near(double one, double other) {
        return Math.abs(one - other) < 0.02 * Math.max(1.0, Math.abs(other));
    }

    private static void compatibility() {
        expect.accept("Forge Touch and Silk Touch exclude each other",
                !Enchantment.areCompatible(holder(MiningEnchantEffects.FORGE_TOUCH), holder(Enchantments.SILK_TOUCH)));
        expect.accept("Meteor Boots and Feather Falling exclude each other",
                !Enchantment.areCompatible(holder(WatcherEnchantEffects.METEOR_BOOTS), holder(Enchantments.FEATHER_FALLING)));
        expect.accept("Ricochet and Piercing exclude each other",
                !Enchantment.areCompatible(holder(ArrowEnchantEffects.RICOCHET), holder(Enchantments.PIERCING)));
        expect.accept("Forge Touch and Fortune go together", Enchantment.areCompatible(holder(MiningEnchantEffects.FORGE_TOUCH), holder(Enchantments.FORTUNE)));
        expect.accept("a shield takes Mirror", holder(ShieldEnchantEffects.MIRROR).value().isSupportedItem(new ItemStack(Items.SHIELD)));
        expect.accept("a shovel takes Tunneler", holder(MiningEnchantEffects.TUNNELER).value().isSupportedItem(new ItemStack(Items.IRON_SHOVEL)));
        expect.accept("leggings take Hidden Seams and boots do not", holder(HiddenSeams.HIDDEN_SEAMS).value().isSupportedItem(new ItemStack(Items.IRON_LEGGINGS))
                && !holder(HiddenSeams.HIDDEN_SEAMS).value().isSupportedItem(new ItemStack(Items.IRON_BOOTS)));
    }

    private static void bloodPrice() {
        Mob one = mob(EntityType.ZOMBIE, 3.0);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
        float plain = struck(one, 10.0f);
        player.setItemInHand(InteractionHand.MAIN_HAND, with(Items.IRON_SWORD, BloodPriceEffects.BLOOD_PRICE, 3));
        player.setHealth(player.getMaxHealth());
        float paid = struck(one, 10.0f);
        expect.accept("Blood Price III does 45% more (" + plain + " to " + paid + ")", near(paid, plain * 1.45));
        float lost = player.getMaxHealth() - player.getHealth();
        expect.accept("and costs 4.5% of the health (" + lost + ")", near(lost, player.getMaxHealth() * 0.045));
        struck(one, 10.0f);
        expect.accept("one swing is paid for once", near(player.getMaxHealth() - player.getHealth(), lost));
        player.setData(EnchantingAttachments.BLOOD_PAID_AT.get(), -1L);
        player.setHealth(1.5f);
        struck(one, 10.0f);
        expect.accept("it leaves one point of health", near(player.getHealth(), 1.0));
        player.setHealth(player.getMaxHealth());
        one.discard();
    }

    private static void frostbite() {
        Mob one = mob(EntityType.ZOMBIE, 3.0);
        Mob beside = mob(EntityType.ZOMBIE, 4.5);
        player.setItemInHand(InteractionHand.MAIN_HAND, with(Items.IRON_SWORD, FrostbiteEffects.FROSTBITE, 3));
        for (int blow = 1; blow < FrostbiteEffects.BLOWS - 3; blow++) {
            struck(one, 1.0f);
        }
        expect.accept("Frostbite III: three blows do not freeze", !FrostbiteEffects.isFrozen(one));
        struck(one, 1.0f);
        expect.accept("the fourth does", FrostbiteEffects.isFrozen(one));
        expect.accept("a frozen mob's tick is left out", net.neoforged.neoforge.event.EventHooks.fireEntityTickPre(one).isCanceled());
        float untouched = beside.getHealth();
        struck(one, 1.0f);
        expect.accept("what the same blow sets off does not break the ice", FrostbiteEffects.isFrozen(one));
        one.getData(EnchantingAttachments.FROST.get()).frozenUntil -= 10L;
        struck(one, 1.0f);
        expect.accept("the next blow breaks it", !FrostbiteEffects.isFrozen(one));
        expect.accept("and hurts the one beside it", beside.getHealth() < untouched);
        for (int blow = 0; blow < 6; blow++) {
            struck(one, 1.0f);
        }
        expect.accept("just thawed, it does not freeze again", !FrostbiteEffects.isFrozen(one));
        one.discard();
        beside.discard();
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static void meteorBoots() {
        Mob one = mob(EntityType.ZOMBIE, 2.0);
        player.setItemSlot(EquipmentSlot.FEET, with(Items.IRON_BOOTS, WatcherEnchantEffects.METEOR_BOOTS, 3));
        player.setHealth(player.getMaxHealth());
        player.invulnerableTime = 0;
        player.causeFallDamage(20.0f, 1.0f, level.damageSources().fall());
        expect.accept("Meteor Boots: a fall of 20 blocks costs nothing", player.getHealth() == player.getMaxHealth());
        expect.accept("and hurts who stands near", one.getHealth() < one.getMaxHealth());
        one.setHealth(one.getMaxHealth());
        one.invulnerableTime = 0;
        player.causeFallDamage(2.0f, 1.0f, level.damageSources().fall());
        expect.accept("a hop of two blocks does nothing", one.getHealth() == one.getMaxHealth());
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
        one.discard();
    }

    private static void gilded() {
        Mob piglin = mob(EntityType.PIGLIN, 3.0);
        Mob brute = mob(EntityType.PIGLIN_BRUTE, 3.0);
        var kind = LivingChangeTargetEvent.LivingTargetType.BEHAVIOR_TARGET;
        expect.accept("a piglin goes for a player without gold", !CommonHooks.onLivingChangeTarget(piglin, player, kind).isCanceled());
        player.setItemSlot(EquipmentSlot.CHEST, with(Items.DIAMOND_CHESTPLATE, GildedEffects.GILDED, 1));
        expect.accept("not for one in Gilded diamond", CommonHooks.onLivingChangeTarget(piglin, player, kind).isCanceled());
        expect.accept("a brute does all the same", !CommonHooks.onLivingChangeTarget(brute, player, kind).isCanceled());
        UUID me = player.getUUID();
        piglin.getBrain().setMemory(MemoryModuleType.ANGRY_AT, me);
        expect.accept("and so does a piglin that was struck", !CommonHooks.onLivingChangeTarget(piglin, player, kind).isCanceled());
        player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        piglin.discard();
        brute.discard();
    }

    /** A wall of 3 x 3 in the air east of the player, who looks at its middle. */
    private static void digging() {
        BlockPos middle = player.blockPosition().offset(3, 1, 0);
        AABB around = new AABB(middle).inflate(6.0);
        List<BlockPos> wall = new ArrayList<>();
        BlockPos.betweenClosed(middle.offset(0, -1, -1), middle.offset(0, 1, 1)).forEach(pos -> wall.add(pos.immutable()));
        List<BlockState> before = wall.stream().map(level::getBlockState).toList();
        for (BlockPos clear : BlockPos.betweenClosed(middle.offset(-2, -1, -1), middle.offset(-1, 1, 1))) {
            level.setBlock(clear, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        player.moveTo(middle.getX() - 2.5, middle.getY() + 0.5 - player.getEyeHeight(), middle.getZ() + 0.5, -90.0f, 0.0f);
        player.setYHeadRot(-90.0f);
        level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);

        wall.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.IRON_ORE.defaultBlockState()));
        player.setItemInHand(InteractionHand.MAIN_HAND, with(Items.DIAMOND_PICKAXE, MiningEnchantEffects.FORGE_TOUCH, 1));
        player.gameMode.destroyBlock(middle);
        expect.accept("Forge Touch: iron ore drops an ingot", lying(around, Items.IRON_INGOT) == 1 && lying(around, Items.RAW_IRON) == 0);
        expect.accept("and one block is one block", wall.stream().filter(pos -> level.getBlockState(pos).isAir()).count() == 1);

        wall.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        level.setBlockAndUpdate(middle.above(), Blocks.OBSIDIAN.defaultBlockState());
        ItemStack pick = with(Items.DIAMOND_PICKAXE, MiningEnchantEffects.TUNNELER, 1);
        player.setItemInHand(InteractionHand.MAIN_HAND, pick);
        player.gameMode.destroyBlock(middle);
        expect.accept("Tunneler: eight of nine are gone", wall.stream().filter(pos -> level.getBlockState(pos).isAir()).count() == 8);
        expect.accept("and the obsidian stands", level.getBlockState(middle.above()).is(Blocks.OBSIDIAN));
        expect.accept("the tool is worn for each", pick.getDamageValue() == 8);

        wall.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState()));
        player.setShiftKeyDown(true);
        player.gameMode.destroyBlock(middle);
        player.setShiftKeyDown(false);
        expect.accept("sneaking digs one", wall.stream().filter(pos -> level.getBlockState(pos).isAir()).count() == 1);

        for (int i = 0; i < wall.size(); i++) {
            level.setBlockAndUpdate(wall.get(i), before.get(i));
        }
        level.getEntitiesOfClass(ItemEntity.class, around).forEach(ItemEntity::discard);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    private static int lying(AABB where, Item item) {
        return level.getEntitiesOfClass(ItemEntity.class, where).stream().map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
    }

    private static void emberWalk() {
        BlockPos under = player.blockPosition().offset(0, 12, 0);
        level.setBlockAndUpdate(under, Blocks.LAVA.defaultBlockState());
        player.moveTo(under.getX() + 0.5, under.getY() + 1.0, under.getZ() + 0.5);
        player.setOnGround(true);
        player.setItemSlot(EquipmentSlot.FEET, with(Items.IRON_BOOTS, OwnEnchantments.key("ember_walk"), 1));
        EnchantmentHelper.runLocationChangedEffects(level, player);
        BlockState crust = level.getBlockState(under);
        expect.accept("Ember Walk hardens lava under the feet (" + crust + ")", crust.is(EnchantingContent.EMBER_CRUST.get()));
        for (int step = 0; step < 4 && level.getBlockState(under).is(EnchantingContent.EMBER_CRUST.get()); step++) {
            level.getBlockState(under).tick(level, under, level.random);
        }
        expect.accept("and after four steps it is lava again", level.getBlockState(under).is(Blocks.LAVA) && level.getFluidState(under).isSource());
        level.setBlockAndUpdate(under, Blocks.AIR.defaultBlockState());
        player.setItemSlot(EquipmentSlot.FEET, ItemStack.EMPTY);
    }

    private static void hiddenSeams() {
        HiddenSeams.open(player);
        expect.accept("Hidden Seams do not open without the leggings", player.containerMenu == player.inventoryMenu);
        player.setItemSlot(EquipmentSlot.LEGS, with(Items.IRON_LEGGINGS, HiddenSeams.HIDDEN_SEAMS, 2));
        HiddenSeams.open(player);
        expect.accept("level II opens two rows", player.containerMenu instanceof ChestMenu menu && menu.getRowCount() == 2);
        if (!(player.containerMenu instanceof ChestMenu menu)) {
            return;
        }
        menu.getSlot(3).set(new ItemStack(Items.DIAMOND, 5));
        menu.getSlot(4).set(with(Items.IRON_SWORD, Soulbound.ENCHANTMENT, 1));
        menu.getSlot(3).getItem().shrink(1);
        menu.getSlot(3).setChanged();
        player.setItemSlot(EquipmentSlot.LEGS, ItemStack.EMPTY);
        expect.accept("they close when the leggings come off", !menu.stillValid(player));
        player.closeContainer();
        var kept = player.getData(EnchantingAttachments.SEAMS.get());
        expect.accept("and keep what was in them", kept.getStackInSlot(3).is(Items.DIAMOND) && kept.getStackInSlot(3).getCount() == 4);

        // looked at before the lowest priority: there GraveStone, in our pack, takes a dead player's things out of the list and into the grave
        List<ItemStack> fell = new ArrayList<>();
        Consumer<LivingDropsEvent> look = event -> event.getDrops().forEach(drop -> fell.add(drop.getItem().copy()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, LivingDropsEvent.class, look);
        try {
            NeoForge.EVENT_BUS.post(new LivingDropsEvent(player, level.damageSources().generic(), new ArrayList<>(), true));
        } finally {
            NeoForge.EVENT_BUS.unregister(look);
        }
        expect.accept("on death the diamonds fall", fell.stream().anyMatch(stack -> stack.is(Items.DIAMOND) && stack.getCount() == 4));
        expect.accept("and the Soulbound sword stays", fell.stream().noneMatch(stack -> stack.is(Items.IRON_SWORD)) && kept.getStackInSlot(4).is(Items.IRON_SWORD)
                && kept.getStackInSlot(3).isEmpty());
        kept.setStackInSlot(4, ItemStack.EMPTY);
    }

    /** What somebody who fights with magic has before the first legendary. */
    private static void magicRoute() {
        expect.accept("Spellwoven and Vitality exclude each other",
                !Enchantment.areCompatible(holder(OwnEnchantments.key("spellwoven")), holder(OwnEnchantments.key("vitality"))));
        expect.accept("a bow takes Spellburst", holder(SpellburstEffects.SPELLBURST).value().isSupportedItem(new ItemStack(Items.BOW)));
        ItemStack chest = with(Items.DIAMOND_CHESTPLATE, OwnEnchantments.key("spellwoven"), 3);
        double[] given = {0.0};
        EnchantmentHelper.forEachModifier(chest, EquipmentSlot.CHEST, (attribute, modifier) -> given[0] += attribute.is(CombatAttributes.MAGIC_POWER.getId()) ? modifier.amount() : 0.0);
        expect.accept("Spellwoven III on one piece gives 6 Magic Power (" + given[0] + ")", near(given[0], 6.0));

        float[] none = burst(0.0);
        float[] thirty = burst(30.0);
        expect.accept("Spellburst III: two hits do nothing to the one beside (" + none[0] + ")", none[0] == 0.0f);
        expect.accept("the third does 9 without Magic Power (" + none[1] + ")", near(none[1], 9.0));
        expect.accept("and 27 with 30 (" + thirty[1] + ")", near(thirty[1], 27.0));
    }

    /** What a monster beside the one that is hit has lost after two hits, and after the third. */
    private static float[] burst(double magicPower) {
        Mob one = mob(EntityType.ZOMBIE, 3.0);
        Mob beside = mob(EntityType.ZOMBIE, 5.0);
        beside.getAttribute(CombatAttributes.MAGIC_RESIST).setBaseValue(0.0);
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("ascension_combat", "enchant_checks");
        AttributeInstance power = player.getAttribute(CombatAttributes.MAGIC_POWER);
        power.addTransientModifier(new AttributeModifier(id, magicPower - power.getValue(), AttributeModifier.Operation.ADD_VALUE));
        player.removeData(EnchantingAttachments.SPELLBURST.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, with(Items.IRON_SWORD, SpellburstEffects.SPELLBURST, 3));
        float full = beside.getHealth();
        struck(one, 1.0f);
        struck(one, 1.0f);
        float two = full - beside.getHealth();
        struck(one, 1.0f);
        float three = full - beside.getHealth();
        power.removeModifier(id);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        one.discard();
        beside.discard();
        return new float[] {two, three};
    }

    private static void put(LibraryMenu menu, ItemStack book) {
        menu.getSlot(LibraryMenu.INPUT).set(book);
        menu.broadcastChanges();
    }

    private static int blanks() {
        return player.getInventory().countItem(Items.BOOK);
    }

    /** Copies in the library add up, what goes past the top becomes experience, and a book it wrote itself counts for nothing. */
    private static void spareBooks() {
        BlockState state = LibraryContent.BLOCK.get().defaultBlockState();
        var library = new EnchantmentLibraryBlockEntity(player.blockPosition(), state);
        var menu = new LibraryMenu(1, player.getInventory(), library, ContainerLevelAccess.NULL);
        String sharpness = Enchantments.SHARPNESS.location().toString();
        player.getInventory().clearContent();
        for (int i = 0; i < 2; i++) {
            put(menu, with(Items.ENCHANTED_BOOK, Enchantments.SHARPNESS, 3));
        }
        expect.accept("two Sharpness III make a IV", library.store().level(sharpness) == 4 && library.store().spare(sharpness) == 0);
        for (int i = 0; i < 3; i++) {
            put(menu, with(Items.ENCHANTED_BOOK, Enchantments.SHARPNESS, 2));
        }
        int at = menu.catalog().indexOf(holder(Enchantments.SHARPNESS));
        expect.accept("three Sharpness II are three quarters of the way to V, and the screen is told", library.store().level(sharpness) == 4 && menu.share(at) == 750);
        var again = new EnchantmentLibraryBlockEntity(player.blockPosition(), state);
        again.loadWithComponents(library.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        expect.accept("that is saved with the block, and comes out of it as books", again.store().spare(sharpness) == 6 && again.store().booksOf(sharpness).equals(List.of(2, 3, 4)));
        expect.accept("no experience yet, and no blank book", library.experience() == 0 && blanks() == 0);
        put(menu, with(Items.ENCHANTED_BOOK, Enchantments.SHARPNESS, 2));
        expect.accept("the fourth makes it V", library.store().level(sharpness) == 5 && library.store().spare(sharpness) == 0 && library.experience() == 0);
        put(menu, with(Items.ENCHANTED_BOOK, Enchantments.SHARPNESS, 3));
        int three = StoredExperience.ofBook(holder(Enchantments.SHARPNESS).value().getMinCost(3));
        expect.accept("one more III becomes " + three + " experience, and the blank book comes back", library.store().level(sharpness) == 5 && library.experience() == three && blanks() == 1);

        ItemStack two = with(Items.ENCHANTED_BOOK, Enchantments.SHARPNESS, 1);
        two.enchant(holder(Enchantments.MENDING), 1);
        int one = StoredExperience.ofBook(holder(Enchantments.SHARPNESS).value().getMinCost(1));
        put(menu, two);
        expect.accept("a book with a new and a spare one teaches the one and pays for the other", library.store().level(Enchantments.MENDING.location().toString()) == 1
                && library.experience() == three + one && blanks() == 1);
        put(menu, with(Items.ENCHANTED_BOOK, Enchantments.VANISHING_CURSE, 1));
        put(menu, with(Items.ENCHANTED_BOOK, Enchantments.VANISHING_CURSE, 1));
        expect.accept("a curse is worth nothing", library.experience() == three + one && blanks() == 2);

        player.setExperienceLevels(30);
        menu.getSlot(LibraryMenu.BLANK).set(new ItemStack(Items.BOOK));
        menu.clickMenuButton(player, at);
        menu.clickMenuButton(player, menu.catalog().size());
        ItemStack written = menu.getSlot(LibraryMenu.OUTPUT).getItem().copy();
        menu.getSlot(LibraryMenu.OUTPUT).set(ItemStack.EMPTY);
        int had = library.experience();
        put(menu, written.copy());
        expect.accept("a book the library wrote is no copy: no experience for it, only the blank book", written.has(LibraryContent.COPY.get()) && library.experience() == had && blanks() == 3);
        var other = new EnchantmentLibraryBlockEntity(player.blockPosition(), state);
        var beside = new LibraryMenu(2, player.getInventory(), other, ContainerLevelAccess.NULL);
        put(beside, written.copy());
        put(beside, written.copy());
        expect.accept("but it teaches another library", other.store().level(sharpness) == 5 && other.experience() == 0 && blanks() == 4);

        player.getInventory().clearContent();
        player.getInventory().setItem(20, with(Items.ENCHANTED_BOOK, Enchantments.SHARPNESS, 5));
        int slot = 0;
        while (menu.getSlot(slot).getContainerSlot() != 20 || menu.getSlot(slot).container != player.getInventory()) {
            slot++;
        }
        menu.quickMoveStack(player, slot);
        menu.broadcastChanges();
        expect.accept("shift-clicked in, the blank book comes back all the same", library.experience() == had + StoredExperience.ofBook(holder(Enchantments.SHARPNESS).value().getMinCost(5))
                && blanks() == 1);
        player.getInventory().clearContent();
        player.setExperienceLevels(0);
        player.setExperiencePoints(0);
    }

    /** Books rolled at the table, all of them spare: what they give back has to stay well under what they cost, or the table makes experience. */
    private static void booksAreNoMint() {
        var offered = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(EnchantmentTags.IN_ENCHANTING_TABLE);
        StringBuilder said = new StringBuilder();
        double most = 0;
        for (int power : new int[] {1, 2, 3, 4, 5, 6, 8, 10, 15, 20, 30}) {
            int pays = power <= 10 ? 1 : power <= 20 ? 2 : 3;     // the cheapest button that can show this power
            double back = 0;
            int rolls = 400;
            for (int i = 0; i < rolls; i++) {
                var list = EnchantmentHelper.selectEnchantment(player.getRandom(), new ItemStack(Items.BOOK), power, offered.stream());
                if (list.size() > 1) {
                    list.remove(player.getRandom().nextInt(list.size()));
                }
                for (var each : list) {
                    back += StoredExperience.ofBook(each.enchantment.value().getMinCost(each.level));
                }
            }
            double share = back / rolls / (StoredExperience.pointsAt(power) - StoredExperience.pointsAt(power - pays));
            most = Math.max(most, share);
            said.append(' ').append(power).append(':').append(Math.round(share * 100)).append('%');
        }
        expect.accept("spare books give back less than the table takes, at every power:" + said, most < 0.95);
    }

    /** The library keeps experience: in, saved, carried as an item, and out again, with nothing won or lost on the way. */
    private static void keptExperience() {
        BlockState state = LibraryContent.BLOCK.get().defaultBlockState();
        var library = new EnchantmentLibraryBlockEntity(player.blockPosition(), state);
        var menu = new LibraryMenu(1, player.getInventory(), library, ContainerLevelAccess.NULL);
        expect.accept("nobody can take experience that is not there", !menu.clickMenuButton(player, LibraryMenu.takeButton(0)));
        player.setExperienceLevels(30);
        player.setExperiencePoints(56);
        expect.accept("all of level 30 and a half goes in", menu.clickMenuButton(player, LibraryMenu.storeButton(0)) && library.experience() == 1395 + 56
                && player.experienceLevel == 0 && player.experienceProgress == 0.0f);
        menu.broadcastChanges();
        expect.accept("the screen is told", menu.storedExperience() == 1451);
        var again = new EnchantmentLibraryBlockEntity(player.blockPosition(), state);
        again.loadWithComponents(library.saveWithFullMetadata(level.registryAccess()), level.registryAccess());
        expect.accept("it is saved with the block", again.experience() == 1451);
        List<ItemStack> drops = Block.getDrops(state, level, player.blockPosition(), library, player, ItemStack.EMPTY);
        expect.accept("and goes with it when it is picked up", drops.size() == 1 && drops.getFirst().getOrDefault(LibraryContent.EXPERIENCE.get(), 0) == 1451);
        var placed = new EnchantmentLibraryBlockEntity(player.blockPosition(), state);
        placed.applyComponentsFromItemStack(drops.getFirst());
        expect.accept("and is there when it is put down", placed.experience() == 1451);
        player.setExperienceLevels(5);
        expect.accept("out again, on top of five levels", menu.clickMenuButton(player, LibraryMenu.takeButton(0)) && library.experience() == 0
                && StoredExperience.pointsOf(player.experienceLevel, player.experienceProgress) == 1451 + 55);
        player.setExperienceLevels(30);
        player.setExperiencePoints(56);
        expect.accept("five levels in, from 30 to 25 with half a bar left", menu.clickMenuButton(player, LibraryMenu.storeButton(5)) && player.experienceLevel == 25
                && Math.abs(player.experienceProgress - 0.5f) < 0.02f && library.experience() + StoredExperience.pointsOf(25, player.experienceProgress) == 1451);
        int fromHighUp = library.experience();
        player.setExperienceLevels(3);
        player.setExperiencePoints(0);
        expect.accept("a friend at level 3 takes ten of them", menu.clickMenuButton(player, LibraryMenu.takeButton(10)) && player.experienceLevel == 13
                && library.experience() == fromHighUp - (StoredExperience.pointsAt(13) - StoredExperience.pointsAt(3)));
        int rest = library.experience();
        expect.accept("asked for more than there is, it gives what there is", menu.clickMenuButton(player, LibraryMenu.takeButton(500)) && library.experience() == 0
                && StoredExperience.pointsOf(player.experienceLevel, player.experienceProgress) == StoredExperience.pointsAt(13) + rest);
        int stands = player.experienceLevel;
        expect.accept("more levels in than there are is all of them", menu.clickMenuButton(player, LibraryMenu.storeButton(stands + 1)) && player.experienceLevel == 0
                && player.experienceProgress == 0.0f);
        player.setExperienceLevels(0);
        player.setExperiencePoints(0);
    }
}

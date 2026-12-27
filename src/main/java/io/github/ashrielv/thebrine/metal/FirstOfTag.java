package io.github.ashrielv.thebrine.metal;

import net.minecraft.util.GsonHelper;
import net.minecraft.resources.ResourceLocation;
import com.google.gson.JsonDeserializationContext;
import com.google.gson.JsonSerializationContext;
import com.google.gson.JsonObject;
import io.github.ashrielv.thebrine.Content;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntry;
import net.minecraft.world.level.storage.loot.entries.LootPoolEntryType;
import net.minecraft.world.level.storage.loot.entries.LootPoolSingletonContainer;
import net.minecraft.world.level.storage.loot.functions.LootItemFunction;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;

/**
 * An entry of a loot table: the first item with a tag, whichever mod it is from. It is always the same one, even if several mods have one.
 * Unlike the game's own entry for tags, it lets others have a go if there is nothing with that tag.
 */
public class FirstOfTag extends LootPoolSingletonContainer {
    private final TagKey<Item> tag;

    private FirstOfTag(TagKey<Item> tag, int weight, int quality, LootItemCondition[] conditions, LootItemFunction[] functions) {
        super(weight, quality, conditions, functions);
        this.tag = tag;
    }

    @Override
    public LootPoolEntryType getType() {
        return Content.FIRST_OF_TAG.get();
    }

    @Override
    public boolean expand(LootContext context, Consumer<LootPoolEntry> entries) {
        return BuiltInRegistries.ITEM.getTagOrEmpty(this.tag).iterator().hasNext() && super.expand(context, entries);
    }

    @Override
    protected void createItemStack(Consumer<ItemStack> stacks, LootContext context) {
        stacks.accept(new ItemStack(BuiltInRegistries.ITEM.getTagOrEmpty(this.tag).iterator().next()));
    }

    public static class Serializer extends LootPoolSingletonContainer.Serializer<FirstOfTag> {
        @Override
        public void serializeCustom(JsonObject json, FirstOfTag entry, JsonSerializationContext context) {
            super.serializeCustom(json, entry, context);
            json.addProperty("name", entry.tag.location().toString());
        }

        @Override
        protected FirstOfTag deserialize(JsonObject json, JsonDeserializationContext context, int weight, int quality, LootItemCondition[] conditions, LootItemFunction[] functions) {
            return new FirstOfTag(TagKey.create(Registries.ITEM, new ResourceLocation(GsonHelper.getAsString(json, "name"))), weight, quality, conditions, functions);
        }
    }
}

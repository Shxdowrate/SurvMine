package ru.survmine.net;

import java.util.*;
import net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import ru.survmine.SurvMine;
import ru.survmine.core.SMWorld;
import ru.survmine.entity.SettlerEntity;
import ru.survmine.item.BlueprintToolItem;
import ru.survmine.item.GunItem;
import ru.survmine.menu.SettlerMenu;
import ru.survmine.settlement.*;
import ru.survmine.task.Resource;
import ru.survmine.task.Task;
import ru.survmine.task.TaskType;

/** Сеть: действия клиента и снимки состояния поселения. */
public final class Net {
	private Net() {
	}

	/** Клиент → сервер: действие с параметрами. */
	public record Action(String action, CompoundTag data) implements CustomPacketPayload {
		public static final Type<Action> TYPE = new Type<>(SurvMine.id("action"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, Action::action, ByteBufCodecs.COMPOUND_TAG, Action::data, Action::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Сервер → клиент: снимок поселения и (опционально) экран, который надо открыть. */
	public record Snapshot(String screen, CompoundTag data) implements CustomPacketPayload {
		public static final Type<Snapshot> TYPE = new Type<>(SurvMine.id("snapshot"));
		public static final StreamCodec<RegistryFriendlyByteBuf, Snapshot> CODEC = StreamCodec.composite(
			ByteBufCodecs.STRING_UTF8, Snapshot::screen, ByteBufCodecs.TRUSTED_COMPOUND_TAG, Snapshot::data, Snapshot::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Сервер → клиент: включены ли механики SurvMine в этом мире. */
	public record WorldInfo(boolean active) implements CustomPacketPayload {
		public static final Type<WorldInfo> TYPE = new Type<>(SurvMine.id("world_info"));
		public static final StreamCodec<RegistryFriendlyByteBuf, WorldInfo> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, WorldInfo::active, WorldInfo::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(Action.TYPE, Action.CODEC);
		PayloadTypeRegistry.clientboundPlay().registerLarge(Snapshot.TYPE, Snapshot.CODEC, 8 * 1024 * 1024);
		PayloadTypeRegistry.clientboundPlay().register(WorldInfo.TYPE, WorldInfo.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(Action.TYPE, (payload, ctx) -> {
			ServerPlayer p = ctx.player();
			try {
				handle(p, payload.action(), payload.data());
			} catch (Exception e) {
				SurvMine.LOGGER.error("Ошибка обработки действия {}", payload.action(), e);
			}
		});
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			sender.sendPacket(new WorldInfo(SMWorld.isActive(server)));
		});
	}

	// ===================================================== открытие экранов

	public static void send(ServerPlayer p, String screen, CompoundTag extra) {
		CompoundTag t = SnapshotBuilder.build(p, (ServerLevel)p.level());
		t.put("extra", extra);
		ServerPlayNetworking.send(p, new Snapshot(screen, t));
	}

	public static void openFlag(ServerPlayer p, BlockPos pos) {
		Settlement s = SettlementData.of((ServerLevel)p.level());
		Building b = s.buildingAtFlag(pos);
		CompoundTag ex = new CompoundTag();
		ex.putLong("pos", pos.asLong());
		if (b != null && b.type == BuildingType.TAVERN) {
			send(p, "tavern", ex);
			return;
		}
		send(p, "flag", ex);
	}

	public static void openPanel(ServerPlayer p, boolean full) {
		if (!SMWorld.isSettlementLevel(p.level())) {
			p.sendSystemMessage(Component.literal("§7Панель поселения доступна только в мирах SurvMine (в верхнем мире)."));
			return;
		}
		send(p, full ? "tavern" : "compact", new CompoundTag());
	}

	public static void openDossier(ServerPlayer p, SettlerEntity e) {
		CompoundTag ex = new CompoundTag();
		ex.putString("uuid", e.getUUID().toString());
		send(p, "dossier", ex);
	}

	public static void openSettler(ServerPlayer p, SettlerEntity e) {
		CompoundTag ex = new CompoundTag();
		ex.putString("uuid", e.getUUID().toString());
		send(p, "", ex);
		p.openMenu(new ExtendedMenuProvider<Integer>() {
			@Override
			public Integer getScreenOpeningData(ServerPlayer player) {
				return e.getId();
			}

			@Override
			public Component getDisplayName() {
				return e.getName();
			}

			@Override
			public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
				return new SettlerMenu(id, inv, e.getId(), e);
			}
		});
	}

	public static void openBlueprintTool(ServerPlayer p, InteractionHand hand) {
		CompoundTag ex = new CompoundTag();
		ex.putString("hand", hand.name());
		ex.put("tool", BlueprintToolItem.data(p.getItemInHand(hand)));
		send(p, "blueprint", ex);
	}

	// ===================================================== обработка действий

	private static UUID uuid(CompoundTag d, String k) {
		try {
			return UUID.fromString(d.getStringOr(k, ""));
		} catch (Exception e) {
			return null;
		}
	}

	private static void handle(ServerPlayer p, String action, CompoundTag d) {
		ServerLevel level = (ServerLevel)p.level();
		if (action.equals("reload")) {
			ItemStack st = p.getMainHandItem();
			if (st.getItem() instanceof GunItem g && !p.getCooldowns().isOnCooldown(st)) g.reload(st, p);
			return;
		}
		if (!SMWorld.isSettlementLevel(level)) return;
		Settlement s = SettlementData.of(level);
		boolean refresh = true;
		String reopen = d.getStringOr("screen", "");
		switch (action) {
			case "refresh" -> {
			}
			case "open_panel" -> {
				openPanel(p, d.getBooleanOr("full", false));
				return;
			}
			case "assign_type" -> {
				BlockPos pos = BlockPos.of(d.getLongOr("pos", 0));
				if (p.blockPosition().distSqr(pos) > 100) return;
				SettlementService.assignType(level, pos, BuildingType.byName(d.getStringOr("type", "")), p);
			}
			case "rescan" -> {
				Building b = s.buildings.get(d.getIntOr("id", -1));
				if (b != null) {
					b.rescan(level);
					Warehouse.invalidate();
					p.sendSystemMessage(Component.literal("§7" + b.displayName() + ": эффективность " + Math.round(b.efficiency * 100) + "%"));
				}
			}
			case "rename_building" -> {
				Building b = s.buildings.get(d.getIntOr("id", -1));
				if (b != null) b.customName = trim(d.getStringOr("name", ""), 32);
			}
			case "rename_settlement" -> {
				String n = trim(d.getStringOr("name", ""), 32);
				if (!n.isBlank()) {
					s.name = n;
					s.log("Поселение переименовано в «" + n + "»");
				}
			}
			case "found" -> {
				Building t = s.tavern();
				if (t == null) {
					p.sendSystemMessage(Component.literal("§cСначала поставьте флаг здания и назначьте тип «Таверна»."));
				} else SettlementService.tryFound(level, s, t.flag, p);
			}
			case "accept" -> SettlementService.accept(level, uuid(d, "uuid"), p);
			case "reject" -> SettlementService.reject(level, uuid(d, "uuid"), p);
			case "dismiss" -> {
				UUID id = uuid(d, "uuid");
				Resident r = id == null ? null : s.residents.get(id);
				if (r != null) {
					s.removeResident(id);
					SettlerEntity e = SettlementService.findEntity(level, id);
					if (e != null) e.setRole(SettlerEntity.Role.LEAVING);
					s.log(r.name + " изгнан(а) из поселения");
				}
			}
			case "add_task" -> addTask(p, level, s, d);
			case "remove_task" -> SettlementService.removeTask(level, d.getIntOr("id", -1));
			case "move_task" -> SettlementService.moveTask(level, d.getIntOr("id", -1), d.getIntOr("dir", 0));
			case "clear_personal" -> {
				Resident r = s.residents.get(uuid(d, "uuid"));
				if (r != null) r.personal.clear();
			}
			case "follow" -> {
				Resident r = s.residents.get(uuid(d, "uuid"));
				if (r != null) toggleFollow(p, s, r);
			}
			case "all_follow" -> {
				for (Resident r : s.residents.values()) {
					boolean has = r.personal.stream().anyMatch(t -> t.type == TaskType.FOLLOW);
					if (!has) toggleFollow(p, s, r);
				}
			}
			case "all_home" -> {
				for (Resident r : s.residents.values()) r.personal.removeIf(t -> t.type == TaskType.FOLLOW || t.type == TaskType.LOOT || t.type == TaskType.GUARD || t.type == TaskType.MOVE);
				s.log(p.getName().getString() + ": все домой!");
			}
			case "loot" -> {
				Resident r = s.residents.get(uuid(d, "uuid"));
				if (r != null) {
					Task t = s.newTask(TaskType.LOOT);
					t.p.putInt("radius", 14);
					t.p.putString("player", p.getUUID().toString());
					r.personal.add(0, t);
				}
			}
			case "open_inventory" -> {
				SettlerEntity e = SettlementService.findEntity(level, uuid(d, "uuid"));
				if (e != null && e.distanceToSqr(p) < 64) {
					openSettler(p, e);
					return;
				} else p.sendSystemMessage(Component.literal("§7Подойдите к жителю ближе, чтобы открыть его инвентарь."));
			}
			case "bp_save" -> {
				InteractionHand hand = hand(d);
				ItemStack tool = p.getItemInHand(hand);
				if (!(tool.getItem() instanceof BlueprintToolItem)) return;
				CompoundTag t = BlueprintToolItem.data(tool);
				if (!t.contains("a") || !t.contains("b")) {
					p.sendSystemMessage(Component.literal("§cСначала отметьте два угла."));
					return;
				}
				BlockPos a = BlockPos.of(t.getLongOr("a", 0)), b = BlockPos.of(t.getLongOr("b", 0));
				int sx = Math.abs(a.getX() - b.getX()) + 1, sy = Math.abs(a.getY() - b.getY()) + 1, sz = Math.abs(a.getZ() - b.getZ()) + 1;
				if (sx > Blueprint.MAX_SIZE || sy > Blueprint.MAX_SIZE || sz > Blueprint.MAX_SIZE) {
					p.sendSystemMessage(Component.literal("§cСлишком большое выделение (максимум " + Blueprint.MAX_SIZE + " по каждой оси)."));
					return;
				}
				String name = trim(d.getStringOr("name", ""), 32);
				if (name.isBlank()) name = "Чертёж " + (s.blueprints.size() + 1);
				Blueprint bp = Blueprint.capture(level, name, a, b);
				bp.author = p.getName().getString();
				s.blueprints.put(name, bp);
				t.remove("a");
				t.remove("b");
				t.putString("sel", name);
				BlueprintToolItem.setData(tool, t);
				s.log("Сохранён чертёж «" + name + "» (" + sx + "×" + sy + "×" + sz + ")");
				p.sendSystemMessage(Component.literal("§aЧертёж «" + name + "» сохранён: " + bp.solidCount() + " блоков."));
			}
			case "bp_delete" -> s.blueprints.remove(d.getStringOr("name", ""));
			case "bp_tool" -> {
				ItemStack tool = p.getItemInHand(hand(d));
				if (!(tool.getItem() instanceof BlueprintToolItem)) return;
				CompoundTag t = BlueprintToolItem.data(tool);
				if (d.contains("paste")) t.putBoolean("paste", d.getBooleanOr("paste", false));
				if (d.contains("sel")) t.putString("sel", d.getStringOr("sel", ""));
				if (d.contains("rot")) t.putInt("rot", Math.floorMod(d.getIntOr("rot", 0), 4));
				if (d.getBooleanOr("clear", false)) {
					t.remove("a");
					t.remove("b");
				}
				BlueprintToolItem.setData(tool, t);
				refresh = false;
			}
			default -> {
				refresh = false;
			}
		}
		SettlementData.dirty(level.getServer());
		if (refresh) {
			CompoundTag ex = d.getCompoundOrEmpty("extra");
			send(p, reopen.isEmpty() ? "" : reopen, ex);
		}
	}

	private static InteractionHand hand(CompoundTag d) {
		return d.getStringOr("hand", "MAIN_HAND").equals("OFF_HAND") ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
	}

	private static String trim(String s, int max) {
		s = s.replace("§", "").trim();
		return s.length() > max ? s.substring(0, max) : s;
	}

	private static void toggleFollow(ServerPlayer p, Settlement s, Resident r) {
		boolean had = r.personal.removeIf(t -> t.type == TaskType.FOLLOW || t.type == TaskType.LOOT);
		if (!had) {
			Task t = s.newTask(TaskType.FOLLOW);
			t.p.putString("player", p.getUUID().toString());
			t.p.putString("name", p.getName().getString());
			r.personal.add(0, t);
			s.releaseGlobal(r);
		}
	}

	private static void addTask(ServerPlayer p, ServerLevel level, Settlement s, CompoundTag d) {
		TaskType type = TaskType.byName(d.getStringOr("type", ""));
		UUID personal = uuid(d, "personal");
		if (personal != null && !s.residents.containsKey(personal)) personal = null;
		Task t = s.newTask(type);
		t.workers = Math.max(1, Math.min(16, d.getIntOr("workers", 1)));
		t.goal = Math.max(1, Math.min(4096, d.getIntOr("goal", 1)));
		switch (type) {
			case WORK -> {
				Building b = s.buildings.get(d.getIntOr("building", -1));
				if (b == null || !b.type.isWorkplace()) {
					p.sendSystemMessage(Component.literal("§cВыберите рабочее здание."));
					return;
				}
				t.p.putInt("building", b.id);
				t.p.putInt("duration", Math.max(0, d.getIntOr("minutes", 0)) * 1200);
				t.goal = 0;
			}
			case GATHER -> {
				t.p.putString("res", Resource.byName(d.getStringOr("res", "WOOD")).name());
				boolean convoy = d.getBooleanOr("convoy", false);
				t.p.putBoolean("convoy", convoy);
				if (convoy) t.p.putString("player", p.getUUID().toString());
			}
			case DELIVER, CRAFT -> {
				String item = d.getStringOr("item", "");
				if (ru.survmine.task.Production.item(item) == net.minecraft.world.item.Items.AIR) {
					p.sendSystemMessage(Component.literal("§cНеизвестный предмет: " + item));
					return;
				}
				t.p.putString("item", item);
				if (type == TaskType.DELIVER) {
					String to = d.getStringOr("to", "player");
					t.p.putString("to", to);
					t.p.putString("player", p.getUUID().toString());
					if (to.equals("building")) t.p.putInt("building", d.getIntOr("building", -1));
				}
			}
			case GUARD, MOVE -> {
				t.p.putLong("pos", d.contains("pos") ? d.getLongOr("pos", 0) : p.blockPosition().asLong());
				t.p.putInt("wait", d.getIntOr("wait", 200));
				t.goal = 0;
			}
			case FOLLOW -> {
				t.p.putString("player", p.getUUID().toString());
				t.p.putString("name", p.getName().getString());
				t.goal = 0;
			}
			case LOOT -> {
				t.p.putInt("radius", 14);
				t.p.putString("player", p.getUUID().toString());
				t.goal = 0;
			}
			case BUILD -> {
				p.sendSystemMessage(Component.literal("§7Стройка размечается чертёжным планшетом (режим «Разметка»)."));
				return;
			}
			default -> t.goal = 0;
		}
		if (personal == null && (type == TaskType.FOLLOW || type == TaskType.GUARD) && t.workers < 1) t.workers = 1;
		SettlementService.addTask(level, t, personal);
		Resident r = personal == null ? null : s.residents.get(personal);
		p.sendSystemMessage(ru.survmine.core.Names.toComponent("§a" + (r == null ? "В общую очередь: " : "Личная задача для " + r.name + ": ") + t.describe(s)));
	}

	@Nullable
	public static String debug(Object o) {
		return String.valueOf(o);
	}

	static ListTag strings(Collection<String> c) {
		ListTag l = new ListTag();
		for (String s : c) l.add(StringTag.valueOf(s));
		return l;
	}
}

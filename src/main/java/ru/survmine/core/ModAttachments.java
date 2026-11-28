package ru.survmine.core;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.network.codec.ByteBufCodecs;
import ru.survmine.SurvMine;

public final class ModAttachments {
	/** Шкала холода игрока 0..100. */
	public static final AttachmentType<Float> COLD = AttachmentRegistry.<Float>builder()
		.persistent(Codec.FLOAT)
		.initializer(() -> 0f)
		.syncWith(ByteBufCodecs.FLOAT, AttachmentSyncPredicate.targetOnly())
		.buildAndRegister(SurvMine.id("cold"));

	public static void init() {
	}
}

package daunleak.base.utils.render;

import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

public interface MultiBufferSource {
    VertexConsumer getBuffer(RenderType renderType);

    static BufferSource immediate(ByteBufferBuilder allocator) {
        return new BufferSource(null, true);
    }

    static BufferSource from(SubmitNodeCollector queue) {
        return new BufferSource(queue, false);
    }

    static BufferSource current() {
        return new BufferSource(null, true);
    }

    static SubmitNodeCollector currentQueue() {
        return QueueHolder.CURRENT;
    }

    static void setCurrentQueue(SubmitNodeCollector queue) {
        QueueHolder.CURRENT = queue;
    }

    final class QueueHolder {
        private static SubmitNodeCollector CURRENT;

        private QueueHolder() {
        }
    }

    final class BufferSource implements MultiBufferSource {
        private final SubmitNodeCollector queue;
        private final boolean useCurrentQueue;
        private final Map<RenderType, RecordingConsumer> consumers = new LinkedHashMap<>();

        private BufferSource(SubmitNodeCollector queue, boolean useCurrentQueue) {
            this.queue = queue;
            this.useCurrentQueue = useCurrentQueue;
        }

        @Override
        public VertexConsumer getBuffer(RenderType renderType) {
            return consumers.computeIfAbsent(renderType, type -> new RecordingConsumer());
        }

        public void endBatch(RenderType... selected) {
            SubmitNodeCollector target = useCurrentQueue ? currentQueue() : queue;
            if (target == null) {
                return;
            }
            PoseStack poseStack = new PoseStack();
            if (selected.length == 0) {
                consumers.forEach((renderType, recording) ->
                        target.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> recording.replay(consumer))
                );
                consumers.clear();
                return;
            }
            for (RenderType renderType : selected) {
                RecordingConsumer recording = consumers.remove(renderType);
                if (recording != null) {
                    target.submitCustomGeometry(poseStack, renderType, (pose, consumer) -> recording.replay(consumer));
                }
            }
        }
    }

    final class RecordingConsumer implements VertexConsumer {
        private final List<Consumer<VertexConsumer>> operations = new ArrayList<>();

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            operations.add(consumer -> consumer.addVertex(x, y, z));
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            operations.add(consumer -> consumer.setColor(red, green, blue, alpha));
            return this;
        }

        @Override
        public VertexConsumer setColor(int color) {
            operations.add(consumer -> consumer.setColor(color));
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            operations.add(consumer -> consumer.setUv(u, v));
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            operations.add(consumer -> consumer.setUv1(u, v));
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            operations.add(consumer -> consumer.setUv2(u, v));
            return this;
        }

        @Override
        public VertexConsumer setUv3(float u, float v) {
            operations.add(consumer -> consumer.setUv3(u, v));
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            operations.add(consumer -> consumer.setNormal(x, y, z));
            return this;
        }

        @Override
        public VertexConsumer setLineWidth(float width) {
            operations.add(consumer -> consumer.setLineWidth(width));
            return this;
        }

        private void replay(VertexConsumer consumer) {
            for (Consumer<VertexConsumer> operation : operations) {
                operation.accept(consumer);
            }
        }
    }
}

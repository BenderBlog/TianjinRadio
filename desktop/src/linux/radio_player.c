#include <gst/gst.h>
#include <glib.h>
#include <stdio.h>
#include <string.h>

static GstElement *player;
static GMainLoop *loop;
static GstElement *speech_valve;
static gchar *speech_id;
static GMutex output_mutex;
static GMutex speech_mutex;

static void emit(const char *event) {
    g_mutex_lock(&output_mutex);
    puts(event);
    fflush(stdout);
    g_mutex_unlock(&output_mutex);
}

static GstFlowReturn on_audio(GstElement *sink, gpointer data) {
    (void)data;
    GstSample *sample = NULL;
    g_signal_emit_by_name(sink, "pull-sample", &sample);
    if (!sample) return GST_FLOW_OK;
    GstBuffer *buffer = gst_sample_get_buffer(sample);
    GstMapInfo map;
    if (gst_buffer_map(buffer, &map, GST_MAP_READ)) {
        g_mutex_lock(&speech_mutex);
        gchar *id = g_strdup(speech_id);
        g_mutex_unlock(&speech_mutex);
        if (id) {
            gchar *encoded = g_base64_encode(map.data, map.size);
            gchar *line = g_strdup_printf("pcm %s %s", id, encoded);
            emit(line);
            g_free(line);
            g_free(encoded);
            g_free(id);
        }
        gst_buffer_unmap(buffer, &map);
    }
    gst_sample_unref(sample);
    return GST_FLOW_OK;
}

static void prepare_speech_sink(void) {
    GError *error = NULL;
    GstElement *sink = gst_parse_bin_from_description(
        "tee name=t t. ! queue ! autoaudiosink "
        "t. ! queue leaky=downstream max-size-buffers=4 ! valve name=speech_gate drop=true "
        "! audioconvert ! audioresample ! audio/x-raw,format=F32LE,rate=16000,channels=1 "
        "! appsink name=speech_sink emit-signals=true sync=false async=false max-buffers=2 drop=true", TRUE, &error);
    if (error || !sink) {
        if (error) g_error_free(error);
        if (sink) gst_object_unref(sink);
        return;
    }
    speech_valve = gst_bin_get_by_name(GST_BIN(sink), "speech_gate");
    GstElement *speech_sink = gst_bin_get_by_name(GST_BIN(sink), "speech_sink");
    if (!speech_valve || !speech_sink) {
        if (speech_valve) gst_object_unref(speech_valve);
        if (speech_sink) gst_object_unref(speech_sink);
        speech_valve = NULL;
        gst_object_unref(sink);
        return;
    }
    g_signal_connect(speech_sink, "new-sample", G_CALLBACK(on_audio), NULL);
    gst_object_unref(speech_sink);
    g_object_set(player, "audio-sink", sink, NULL);
    gst_object_unref(sink);
}

static gboolean handle_bus(GstBus *bus, GstMessage *message, gpointer data) {
    (void)bus;
    (void)data;
    switch (GST_MESSAGE_TYPE(message)) {
        case GST_MESSAGE_ERROR:
        case GST_MESSAGE_EOS:
            emit("error");
            break;
        case GST_MESSAGE_BUFFERING:
            emit("buffering");
            break;
        case GST_MESSAGE_STATE_CHANGED:
            if (GST_MESSAGE_SRC(message) == GST_OBJECT(player)) {
                GstState old_state, state, pending;
                gst_message_parse_state_changed(message, &old_state, &state, &pending);
                if (state == GST_STATE_PLAYING) emit("playing");
                else if (state == GST_STATE_PAUSED) emit("paused");
            }
            break;
        default:
            break;
    }
    return G_SOURCE_CONTINUE;
}

static gboolean handle_input(GIOChannel *channel, GIOCondition condition, gpointer data) {
    (void)data;
    if (condition & (G_IO_HUP | G_IO_ERR)) {
        g_main_loop_quit(loop);
        return G_SOURCE_REMOVE;
    }
    gchar *line = NULL;
    if (g_io_channel_read_line(channel, &line, NULL, NULL, NULL) != G_IO_STATUS_NORMAL) return G_SOURCE_CONTINUE;
    g_strchomp(line);
    if (g_str_has_prefix(line, "play ")) {
        gsize length;
        guchar *decoded = g_base64_decode(line + 5, &length);
        gchar *url = g_strndup((gchar *)decoded, length);
        gst_element_set_state(player, GST_STATE_NULL);
        g_object_set(player, "uri", url, NULL);
        if (gst_element_set_state(player, GST_STATE_PLAYING) == GST_STATE_CHANGE_FAILURE) emit("error");
        g_free(url);
        g_free(decoded);
    } else if (strcmp(line, "pause") == 0) {
        gst_element_set_state(player, GST_STATE_PAUSED);
    } else if (strcmp(line, "resume") == 0) {
        gst_element_set_state(player, GST_STATE_PLAYING);
    } else if (g_str_has_prefix(line, "speech ")) {
        if (!speech_valve) emit("speech_error");
        else {
            g_mutex_lock(&speech_mutex);
            g_free(speech_id);
            speech_id = g_strdup(line + 7);
            g_mutex_unlock(&speech_mutex);
            g_object_set(speech_valve, "drop", FALSE, NULL);
        }
    } else if (strcmp(line, "speech-off") == 0) {
        if (speech_valve) g_object_set(speech_valve, "drop", TRUE, NULL);
        g_mutex_lock(&speech_mutex);
        g_clear_pointer(&speech_id, g_free);
        g_mutex_unlock(&speech_mutex);
    } else if (strcmp(line, "quit") == 0) {
        g_main_loop_quit(loop);
    }
    g_free(line);
    return G_SOURCE_CONTINUE;
}

int main(int argc, char **argv) {
    gst_init(&argc, &argv);
    player = gst_element_factory_make("playbin3", NULL);
    if (!player) {
        emit("error");
        return 1;
    }
    prepare_speech_sink();
    loop = g_main_loop_new(NULL, FALSE);
    GstBus *bus = gst_element_get_bus(player);
    gst_bus_add_watch(bus, handle_bus, NULL);
    GIOChannel *input = g_io_channel_unix_new(0);
    g_io_add_watch(input, G_IO_IN | G_IO_HUP | G_IO_ERR, handle_input, NULL);
    g_main_loop_run(loop);
    gst_element_set_state(player, GST_STATE_NULL);
    g_io_channel_unref(input);
    gst_object_unref(bus);
    gst_object_unref(player);
    if (speech_valve) gst_object_unref(speech_valve);
    g_free(speech_id);
    g_main_loop_unref(loop);
    return 0;
}

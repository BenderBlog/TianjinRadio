#include <gst/gst.h>
#include <glib.h>
#include <stdio.h>
#include <string.h>

static GstElement *player;
static GMainLoop *loop;

static void emit(const char *event) {
    puts(event);
    fflush(stdout);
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
    g_main_loop_unref(loop);
    return 0;
}

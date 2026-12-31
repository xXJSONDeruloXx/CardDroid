from pathlib import Path
import shutil

src = Path("src/hw/input")
shutil.copyfile(Path(__file__).with_name("tablet.c"), src/"card-tablet.inc")
def change(name, before, after):
    path = src/name
    text = path.read_text()
    assert text.count(before)==1
    path.write_text(text.replace(before, after))

change("ps2.c", "static void ps2_mouse_event(", """#include "card-tablet.inc"

static void ps2_mouse_event(""")
change("ps2.c", "    case INPUT_EVENT_KIND_REL:", """    case INPUT_EVENT_KIND_ABS:
        if (evt->abs.axis == INPUT_AXIS_X) {
            card_x = evt->abs.value * 2;
            s->mouse_dx++;
        } else if (evt->abs.axis == INPUT_AXIS_Y) {
            card_y = evt->abs.value * 2;
            s->mouse_dy++;
        }
        break;
    case INPUT_EVENT_KIND_REL:""")
change("ps2.c","INPUT_EVENT_MASK_BTN | INPUT_EVENT_MASK_REL,","INPUT_EVENT_MASK_BTN | INPUT_EVENT_MASK_REL | INPUT_EVENT_MASK_ABS,")
# The guest reserves event3 for its PS/2 mouse. Keep event2 enumerated.
change("hid.c","INPUT_EVENT_MASK_BTN | INPUT_EVENT_MASK_ABS,","0,")

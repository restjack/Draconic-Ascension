# Weave I/O channel jewels (#565, #597): one column per tier west to east (Drake, Wyvern, Draconic, Chaotic, Creative).
# z 0: a new I/O, every jewel dark (no colour used). z 3: lit, each of its six sides with an item In and a fluid In
# switched on in its own colour (12 colours, in channel order; past the tier's colours the sockets stay empty);
# nothing is next to them, so nothing moves and no jewel pulses (the powered showcase's Weave loops pulse after
# /da devshowcase bind). z 6: Control set to Always off, every jewel grey. da:all_showcase runs it 40 west, 78 south.
fill ~-1 ~-1 ~-1 ~13 ~-1 ~7 minecraft:smooth_stone
fill ~-1 ~ ~-1 ~13 ~3 ~7 minecraft:air
setblock ~0 ~ ~0 draconicascension:drake_weave_io
setblock ~0 ~ ~3 draconicascension:drake_weave_io{weave:{io:[{i:{in:{on:1b,s:{c:14}}},f:{in:{on:1b,s:{c:1}}}},{i:{in:{on:1b,s:{c:11}}},f:{in:{on:1b,s:{c:0}}}},{i:{in:{on:1b,s:{c:13}}},f:{in:{on:1b,s:{c:6}}}},{i:{in:{on:1b,s:{c:4}}},f:{in:{on:1b,s:{c:5}}}},{i:{in:{on:1b,s:{c:10}}},f:{in:{on:1b,s:{c:3}}}},{i:{in:{on:1b,s:{c:9}}},f:{in:{on:1b,s:{c:2}}}}]}}
setblock ~0 ~ ~6 draconicascension:drake_weave_io{weave:{red:3}}
setblock ~3 ~ ~0 draconicascension:wyvern_weave_io
setblock ~3 ~ ~3 draconicascension:wyvern_weave_io{weave:{io:[{i:{in:{on:1b,s:{c:14}}},f:{in:{on:1b,s:{c:1}}}},{i:{in:{on:1b,s:{c:11}}},f:{in:{on:1b,s:{c:0}}}},{i:{in:{on:1b,s:{c:13}}},f:{in:{on:1b,s:{c:6}}}},{i:{in:{on:1b,s:{c:4}}},f:{in:{on:1b,s:{c:5}}}},{i:{in:{on:1b,s:{c:10}}},f:{in:{on:1b,s:{c:3}}}},{i:{in:{on:1b,s:{c:9}}},f:{in:{on:1b,s:{c:2}}}}]}}
setblock ~3 ~ ~6 draconicascension:wyvern_weave_io{weave:{red:3}}
setblock ~6 ~ ~0 draconicascension:draconic_weave_io
setblock ~6 ~ ~3 draconicascension:draconic_weave_io{weave:{io:[{i:{in:{on:1b,s:{c:14}}},f:{in:{on:1b,s:{c:1}}}},{i:{in:{on:1b,s:{c:11}}},f:{in:{on:1b,s:{c:0}}}},{i:{in:{on:1b,s:{c:13}}},f:{in:{on:1b,s:{c:6}}}},{i:{in:{on:1b,s:{c:4}}},f:{in:{on:1b,s:{c:5}}}},{i:{in:{on:1b,s:{c:10}}},f:{in:{on:1b,s:{c:3}}}},{i:{in:{on:1b,s:{c:9}}},f:{in:{on:1b,s:{c:2}}}}]}}
setblock ~6 ~ ~6 draconicascension:draconic_weave_io{weave:{red:3}}
setblock ~9 ~ ~0 draconicascension:chaotic_weave_io
setblock ~9 ~ ~3 draconicascension:chaotic_weave_io{weave:{io:[{i:{in:{on:1b,s:{c:14}}},f:{in:{on:1b,s:{c:1}}}},{i:{in:{on:1b,s:{c:11}}},f:{in:{on:1b,s:{c:0}}}},{i:{in:{on:1b,s:{c:13}}},f:{in:{on:1b,s:{c:6}}}},{i:{in:{on:1b,s:{c:4}}},f:{in:{on:1b,s:{c:5}}}},{i:{in:{on:1b,s:{c:10}}},f:{in:{on:1b,s:{c:3}}}},{i:{in:{on:1b,s:{c:9}}},f:{in:{on:1b,s:{c:2}}}}]}}
setblock ~9 ~ ~6 draconicascension:chaotic_weave_io{weave:{red:3}}
setblock ~12 ~ ~0 draconicascension:creative_weave_io
setblock ~12 ~ ~3 draconicascension:creative_weave_io{weave:{io:[{i:{in:{on:1b,s:{c:14}}},f:{in:{on:1b,s:{c:1}}}},{i:{in:{on:1b,s:{c:11}}},f:{in:{on:1b,s:{c:0}}}},{i:{in:{on:1b,s:{c:13}}},f:{in:{on:1b,s:{c:6}}}},{i:{in:{on:1b,s:{c:4}}},f:{in:{on:1b,s:{c:5}}}},{i:{in:{on:1b,s:{c:10}}},f:{in:{on:1b,s:{c:3}}}},{i:{in:{on:1b,s:{c:9}}},f:{in:{on:1b,s:{c:2}}}}]}}
setblock ~12 ~ ~6 draconicascension:creative_weave_io{weave:{red:3}}

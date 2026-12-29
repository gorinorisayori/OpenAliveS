package org.aliveclean;

/** Original preset variants; parameters come from MIUIAod's preset catalog. */
final class NativeHyperOsStyles {
    static final class Style {
        final String id,template,title,preview;
        final int variant,font,weight;
        final boolean vertical;
        Style(String suffix,String template,int variant,int font,int weight,boolean vertical,String title){
            this.id="org.aliveclean.clock.hyperos."+suffix;this.template=template;this.variant=variant;
            this.font=font;this.weight=weight;this.vertical=vertical;this.title=title;
            this.preview="hyperos-"+suffix.replace('.','-')+".png";
        }
    }
    static final Style[] ALL={
        new Style("classic.vertical","classic_plus",21,21,420,true,"HyperOS · Classic vertical"),
        new Style("classic.horizontal","classic",21,21,420,false,"HyperOS · Classic horizontal"),
        new Style("all_in_one.1","all_in_one",1,21,420,false,"HyperOS · Classic large"),
        new Style("all_in_one.2","all_in_one",2,21,378,false,"HyperOS · Classic horizontal, new"),
        new Style("all_in_one.3","all_in_one",3,21,420,true,"HyperOS · Classic two-line"),
        new Style("all_in_one.4","all_in_one",4,21,700,true,"HyperOS · Large A"),
        new Style("all_in_one.5","all_in_one",5,22,450,false,"HyperOS · Large B"),
        new Style("all_in_one.6","all_in_one",6,21,700,false,"HyperOS · Magazine digits"),
        new Style("all_in_one.7","all_in_one",7,22,450,true,"HyperOS · Large C"),
        new Style("all_in_one.8","all_in_one",8,23,630,false,"HyperOS · Large D"),
        new Style("rhombus.4","rhombus",4,21,420,true,"HyperOS · Rhombus"),
        new Style("eastern_a.1","eastern_a",1,21,420,true,"HyperOS · Eastern art A"),
        new Style("eastern_b.2","eastern_b",2,21,420,true,"HyperOS · Eastern art B"),
        new Style("eastern_c.1","eastern_c",1,21,420,true,"HyperOS · Eastern art C"),
        new Style("magazine_a.3","magazine_a",3,21,420,false,"HyperOS · Magazine A"),
        new Style("magazine_b.1","magazine_b",1,21,420,false,"HyperOS · Magazine B"),
        new Style("magazine_c.5","magazine_c",5,21,420,false,"HyperOS · Magazine C"),
        new Style("doodle.1","doodle",1,21,420,false,"HyperOS · Doodle 1")
    };
    // Previously saved English presets remain loadable as the Chinese layout;
    // the removed preset is no longer offered in the selector.
    static Style find(String id){
        if("org.aliveclean.clock.hyperos.doodle.2".equals(id))
            return new Style("doodle.2","doodle",1,21,420,false,"HyperOS · Doodle 1");
        for(Style style:ALL)if(style.id.equals(id))return style;return null;
    }
    private NativeHyperOsStyles(){}
}

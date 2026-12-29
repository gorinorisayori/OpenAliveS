package org.aliveclean;

import android.icu.util.ChineseCalendar;
import android.icu.util.Calendar;
import android.icu.util.TimeZone;
import java.util.Locale;

/** Calendar calculation uses the platform ICU data and the user's current time zone. */
final class AodCalendar {
    // Pinyin names of the ten heavenly stems and twelve earthly branches.
    private static final String[] STEMS={"Jia","Yi","Bing","Ding","Wu","Ji","Geng","Xin","Ren","Gui"};
    private static final String[] BRANCHES={"Zi","Chou","Yin","Mao","Chen","Si","Wu","Wei","Shen","You","Xu","Hai"};
    /** Lunar date with English labels, for example "Bing-Wu year · month 7, day 27". */
    static String lunar(long now,String zone){
        ChineseCalendar c=new ChineseCalendar(TimeZone.getTimeZone(zone),Locale.CHINA);
        c.setTimeInMillis(now);
        int year=c.get(Calendar.YEAR)-1,month=c.get(Calendar.MONTH),day=c.get(Calendar.DATE);
        return STEMS[year%10]+"-"+BRANCHES[year%12]+" year · "+(c.get(Calendar.IS_LEAP_MONTH)==1?"leap ":"")+"month "+(month+1)+", day "+day;
    }
}

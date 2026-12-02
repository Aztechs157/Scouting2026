package com.example.roboticsscoutingmatchapp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/**
 * Unit tests for {@link MatchData}. MatchData is plain Java (no Android classes), so these
 * run on your computer in a second with {@code .\gradlew test}, no tablet needed.
 */
public class MatchDataTest {

    /**
     * One CSV line exactly as activityAfterMatch writes it: 29 values, each followed by a comma.
     * Columns: comp, version, scout, team, color, match, preload |
     *          startPos, autoShots, autoAcc, autoPassed, autoHang |
     *          teleShots, teleAcc, telePassed, climb, climbTime, accuracyPos |
     *          overBump, underTrench, defense?, collected, passed, didNothing, other,
     *          defenseReceived, stopReason, rank, comments
     */
    private static final String SAMPLE_LINE =
            "NERD,2,Leo,157,Blue,12,True,"
            + "Position 1,20,75%,3,True,"
            + "40,50%,5,Level 2,10,When moving,"
            + "True,False,False,True,False,False,False,Light Defense,Not Stopped,Rank 1,good driver,";

    private static MatchData parse(String line) {
        // Same split the Data Hub uses. The -1 keeps empty values at the end of the line.
        return new MatchData(line.split(",", -1));
    }

    @Test
    public void parsesEachColumnIntoTheRightField() {
        MatchData m = parse(SAMPLE_LINE);
        assertEquals("NERD", m.competition);
        assertEquals(2, m.dataVersion);
        assertEquals("157", m.teamNum);
        assertEquals("12", m.matchNum);
        assertTrue(m.preloadedFuel);           // "True" -> true (parseBoolean ignores case)
        assertEquals(20, m.autoScored);
        assertEquals("75%", m.autoAccuracy);
        assertTrue(m.autoHang);
        assertEquals("Level 2", m.hangStatus);
        assertTrue(m.overBump);
        assertFalse(m.underTrench);
        assertEquals("good driver", m.comments);
    }

    @Test
    public void fuelScoredIsShotsTimesAccuracy() {
        MatchData m = parse(SAMPLE_LINE);
        assertEquals(15, m.getCalculatedAutoScoredWhole());   // 20 shots * 0.75
        assertEquals(20, m.getCalculatedTeleopScoredWhole()); // 40 shots * 0.50
    }

    @Test
    public void scoreAddsClimbPoints() {
        MatchData m = parse(SAMPLE_LINE);
        assertEquals(15 + 15, m.getCalculatedAutoScore(), 0.001);   // fuel + auto climb bonus
        assertEquals(20 + 20, m.getCalculatedTeleopScore(), 0.001); // fuel + Level 2 climb
        assertEquals(70, m.getTotalScore(), 0.001);
    }

    @Test
    public void didNotClimbIsWorthZero() {
        // The TeleOp "no climb" radio button's text is "None" (@string/nothing).
        // getClimbPoints() falls through to `default: return 0`.
        MatchData m = parse(SAMPLE_LINE.replace("Level 2", "None"));
        assertEquals(0, m.getClimbPoints());
    }

    @Test
    public void accuracyBucketsUseTheButtonLabels() {
        MatchData low = parse(SAMPLE_LINE.replace("75%", "Less Than 10%"));
        assertEquals(1, low.getCalculatedAutoScoredWhole());  // 20 * 0.05 = 1

        MatchData high = parse(SAMPLE_LINE.replace("75%", "More than 95%"));
        assertEquals(19, high.getCalculatedAutoScoredWhole()); // 20 * 0.97 = 19.4 -> 19
    }

    @Test
    public void roundsToTheNearestWholePiece() {
        // 7 shots * 0.25 = 1.75 -> 2
        MatchData m = parse(SAMPLE_LINE.replace("Position 1,20,75%", "Position 1,7,25%"));
        assertEquals(2, m.getCalculatedAutoScoredWhole());
    }

    @Test
    public void emptyCommentsNeedSplitWithMinusOne() {
        String noComment = SAMPLE_LINE.replace("good driver", "");

        // A plain split(",") silently DROPS empty strings at the end of the line,
        // so the row looks too short and MatchData rejects it.
        assertNull(new MatchData(noComment.split(",")).teamNum);

        // split(",", -1) keeps them, so the row is accepted.
        assertEquals("157", parse(noComment).teamNum);
    }

    @Test
    public void rowsThatAreTooShortAreIgnored() {
        // e.g. a 2025 file or a half-written line: fields are left null, and the loader skips it
        assertNull(parse("WPI,1,Akash,157,Red").teamNum);
    }
}

package org.dustyroom.notes.support.page;

import java.util.List;
import java.util.Map;
import lombok.Getter;
import org.dustyroom.notes.be.models.ImagePlacement;

@Getter
class PageCase {
    private int width;
    private int height;
    private String image;
    private String tiff;
    private Map<String, StrokeLine> strokes;
    private Map<String, InkMoveCase> moves;
    private Map<String, ImagePlacement> placements;
    private Map<String, HistoryState> history;
    private Map<String, RasterProbe> samples;
    private Map<String, List<String>> checkpointSamples = Map.of();
}

/*
 * Copyright (c) 2026 Jannis Scheibe <jannis@tadris.de>
 *
 * This file is part of FitoTrack
 *
 * FitoTrack is free software: you can redistribute it and/or modify
 *     it under the terms of the GNU General Public License as published by
 *     the Free Software Foundation, either version 3 of the License, or
 *     (at your option) any later version.
 *
 *     FitoTrack is distributed in the hope that it will be useful,
 *     but WITHOUT ANY WARRANTY; without even the implied warranty of
 *     MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 *     GNU General Public License for more details.
 *
 *     You should have received a copy of the GNU General Public License
 *     along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package de.tadris.fitness.util.export.gpx;

import android.annotation.SuppressLint;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.fasterxml.jackson.dataformat.xml.ser.ToXmlGenerator;

import java.io.IOException;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.TimeZone;

import de.tadris.fitness.data.HeartRateSample;
import de.tadris.fitness.data.RouteSample;
import de.tadris.fitness.data.Workout;
import de.tadris.fitness.data.WorkoutData;
import de.tadris.fitness.util.export.IWorkoutExporter;
import de.tadris.fitness.util.export.gpx.model.Gpx;
import de.tadris.fitness.util.export.gpx.model.GpxTpxExtension;
import de.tadris.fitness.util.export.gpx.model.Metadata;
import de.tadris.fitness.util.export.gpx.model.Track;
import de.tadris.fitness.util.export.gpx.model.TrackPoint;
import de.tadris.fitness.util.export.gpx.model.TrackPointExtensions;
import de.tadris.fitness.util.export.gpx.model.TrackSegment;

public class GpxExporter implements IWorkoutExporter {

    private static final java.time.format.DateTimeFormatter ISO_FORMATTER =
            java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'")
                    .withZone(java.time.ZoneOffset.UTC);

    public GpxExporter() {
    }

    @Override
    public void exportWorkout(WorkoutData data, OutputStream fileStream) throws IOException {
        XmlMapper mapper = new XmlMapper();
        mapper.enable(SerializationFeature.INDENT_OUTPUT);
        mapper.enable(ToXmlGenerator.Feature.WRITE_XML_DECLARATION);
        mapper.disable(JsonGenerator.Feature.AUTO_CLOSE_TARGET); // don't close output stream
        mapper.writeValue(fileStream, getGpxFromWorkout(data));
    }

    private Gpx getGpxFromWorkout(WorkoutData data) {
        Workout workout = data.getWorkout();
        Track track = getTrackFromWorkout(data, 0);
        ArrayList<Track> tracks = new ArrayList<>();
        tracks.add(track);
        Metadata meta = new Metadata(workout.getSafeComment(), workout.getComment(), getDateTime(workout.getStart()));
        return new Gpx("1.1", "Fit-Track_Fork", meta, tracks);
    }

    private Track getTrackFromWorkout(WorkoutData data, int number) {
        Workout workout = data.getWorkout();
        Track track = new Track();
        track.setNumber(number);
        track.setName(workout.getComment());
        track.setCmt(workout.getComment());
        track.setDesc(workout.getComment());
        track.setSrc("Fit-Track_Fork");
        track.setType(workout.getWorkoutTypeId());

        TrackSegment segment = new TrackSegment();
        ArrayList<TrackPoint> trkpt = new ArrayList<>();

        java.util.List<HeartRateSample> hrSamples = data.getHeartRateSamples();
        int hrIndex = 0;
        for (RouteSample sample : data.getSamples()) {
            long time = sample.getTimestamp();
            while (hrIndex < hrSamples.size() && hrSamples.get(hrIndex).getTimestamp() <= time) {
                hrIndex++;
            }
            int hr = hrIndex < hrSamples.size() ? hrSamples.get(hrIndex).getHeartRate() : 0;
            trkpt.add(new TrackPoint(
                    sample.getLatitude(),
                    sample.getLongitude(),
                    sample.getElevationMSL(),
                    getDateTime(time),
                    new TrackPointExtensions(sample.getSpeed(), new GpxTpxExtension(hr))
            ));
        }
        segment.setTrkpt(trkpt);

        ArrayList<TrackSegment> segments = new ArrayList<>();
        segments.add(segment);
        track.setTrkseg(segments);

        return track;
    }

    private String getDateTime(long time) {
        return ISO_FORMATTER.format(java.time.Instant.ofEpochMilli(time));
    }

    private String getDateTime(Date date) {
        return getDateTime(date.getTime());
    }
}

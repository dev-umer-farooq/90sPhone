package com.ninetiesphone;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;

import java.io.File;

/** Finds the optional picture for a person by name; see {@link Family}. */
final class Faces {
    private Faces() {
    }

    /** The person's photo, or null when the family has not added one. */
    static Bitmap load(Context c, String name) {
        File f = Family.face(c, name);
        return f == null ? null : BitmapFactory.decodeFile(f.getAbsolutePath());
    }
}

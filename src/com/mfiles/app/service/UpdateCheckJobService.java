package com.mfiles.app.service;

import android.app.job.JobParameters;
import android.app.job.JobService;
import com.mfiles.app.util.PrefsManager;
import com.mfiles.app.util.UpdateChecker;

/**
 * Periodic background JobService that checks GitHub Releases for new M Files builds
 * and posts a system notification with the update size when available.
 */
public class UpdateCheckJobService extends JobService {
    @Override
    public boolean onStartJob(JobParameters params) {
        PrefsManager prefs = new PrefsManager(this);
        if (!prefs.isAutoUpdate()) {
            return false;
        }
        UpdateChecker.checkInBackground(getApplicationContext(), () -> jobFinished(params, false));
        return true;
    }

    @Override
    public boolean onStopJob(JobParameters params) {
        return true;
    }
}

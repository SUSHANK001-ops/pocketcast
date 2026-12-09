//! A/V sync: manual offset plus auto-calibration from timestamps.
//! The phone is authoritative for playback alignment; the desktop only needs to
//! stamp audio PTS consistently and offer the user offset. This helper computes
//! the running mean skew so the UI can suggest an offset.

use std::collections::VecDeque;

pub struct SyncEstimator {
    window: VecDeque<i64>,
    capacity: usize,
    manual_offset_ms: i32,
}

impl SyncEstimator {
    pub fn new(manual_offset_ms: i32) -> Self {
        SyncEstimator { window: VecDeque::new(), capacity: 250, manual_offset_ms }
    }

    pub fn set_manual_offset(&mut self, ms: i32) {
        self.manual_offset_ms = ms.clamp(-500, 500);
    }

    /// Feed one (video_pts - audio_pts) skew sample in microseconds.
    pub fn observe(&mut self, skew_micros: i64) {
        if self.window.len() == self.capacity {
            self.window.pop_front();
        }
        self.window.push_back(skew_micros);
    }

    /// Suggested total offset (ms) = mean skew + user manual offset.
    pub fn suggested_offset_ms(&self) -> i32 {
        if self.window.is_empty() {
            return self.manual_offset_ms;
        }
        let sum: i64 = self.window.iter().sum();
        let mean_ms = (sum / self.window.len() as i64) / 1000;
        (mean_ms as i32 + self.manual_offset_ms).clamp(-500, 500)
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn mean_skew_plus_manual() {
        let mut s = SyncEstimator::new(50);
        for v in [20_000, 40_000, 60_000] {
            s.observe(v);
        }
        // mean 40ms + 50ms manual
        assert_eq!(s.suggested_offset_ms(), 90);
    }

    #[test]
    fn clamps_to_range() {
        let mut s = SyncEstimator::new(500);
        s.observe(400_000);
        assert_eq!(s.suggested_offset_ms(), 500);
    }
}

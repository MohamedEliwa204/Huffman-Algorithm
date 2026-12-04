package p1;

import java.util.Arrays;
import java.util.Comparator;

public class Solve2 {
    public static long maxWeight(int[][] activities) {
        int n = activities.length;
        if (n == 0) {
            return 0;
        }
        // Sort by finish time ascending
        Arrays.sort(activities, Comparator.comparingInt(a -> a[1]));
        long[] dp = new long[n];
        dp[0] = activities[0][2];
        for (int i = 1; i < n; i++) {
            long take = activities[i][2];
            int prev = p(i, activities);
            if(prev != -1){
                take += dp[prev];
            }
            long leave = dp[i-1];
            dp[i] = Math.max(take, leave);
        }
        return dp[n-1];
    }

    //p(i) the bigest index of an interval compatible with i
    private static int p( int idx, int[][] activities) {
        int low = 0, high = idx - 1, ans = -1;
        while (low <= high) {
            int mid = low + (high - low) / 2;
            if (activities[mid][1] <= activities[idx][0]) {
                ans = mid;
                low = mid + 1;
            } else {
                high = mid - 1;
            }
        }
        return ans;
    }
}
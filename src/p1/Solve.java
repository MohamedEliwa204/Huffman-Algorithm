package p1;

import java.util.Arrays;
import java.util.Comparator;

public class Solve {
    public static long maxWeight(int[][] activities) {
        int n = activities.length;
        if (n == 0) {
            return 0;
        }
        // Sort by finish time ascending
        Arrays.sort(activities, Comparator.comparingInt(a -> a[1]));
        Long[] dp = new Long[n];
        return solve(n-1, activities, dp);
    }

    private static long solve(int idx, int[][] activities, Long[] dp){
        if(idx < 0){
            return 0;
        }
        if(dp[idx] != null){
            return dp[idx];
        }
        long take = activities[idx][2] + solve(p(idx, activities), activities, dp);
        long leave = solve(idx-1, activities, dp);
        return dp[idx] = Math.max(take, leave);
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
p = '/workspace/mero-explorer/app/src/main/java/app/mero/explorer/LongPressList.java'
s = open(p, encoding='utf-8').read()
s = s.replace("""                    if (host instanceof android.widget.AdapterView) {
                        android.widget.AdapterView<?> view = (android.widget.AdapterView<?>) host;
                        int[] location = new int[2];
                        view.getLocationOnScreen(location);
                        int x = (int) event.getRawX() - location[0];
                        int y = (int) event.getRawY() - location[1];
                        position = view.pointToPosition(x, y);
                    } else {
                        position = -1;
                    }""",
"""                    position = pointToPosition(host, event.getRawX(), event.getRawY());""")
s = s.replace("""        boolean watch(final View host, MotionEvent event, String where) {""",
"""        /** The row under the finger, worked out from the touch's place on the screen. */
        private static int pointToPosition(View host, float rawX, float rawY) {
            if (host instanceof android.widget.AbsListView) {
                android.widget.AbsListView view = (android.widget.AbsListView) host;
                int[] location = new int[2];
                view.getLocationOnScreen(location);
                int x = (int) rawX - location[0];
                int y = (int) rawY - location[1];
                return view.pointToPosition(x, y);
            }
            return -1;
        }

        boolean watch(final View host, MotionEvent event, String where) {""")
open(p, 'w', encoding='utf-8').write(s)
print('fixed')

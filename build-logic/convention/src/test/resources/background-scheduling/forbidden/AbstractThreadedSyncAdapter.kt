package fixture

import android.content.Context

abstract class Adapter(context: Context) : AbstractThreadedSyncAdapter(context, true)

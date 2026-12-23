package it.polimi.webeep.feature.dashboard.presentation

/**
 * True if the system refused the notification permission without asking, as it does after two refusals. Android does not say
 * so: the only sign is that it advises no explanation, neither before the request nor after it. A first refusal makes it
 * advise one afterwards, a second one had it advised before.
 */
internal fun refusedWithoutAsking(granted: Boolean, explainBefore: Boolean, explainAfter: Boolean): Boolean =
    !granted && !explainBefore && !explainAfter

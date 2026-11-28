import React, { useEffect, useState } from 'react';
import { AppState, Text } from 'react-native';
import { fetch as expoFetch } from 'expo/fetch';

const MIN_RETRY = 3000;
const MAX_RETRY = 30000;
const STREAM_TIMEOUT = 50000;
const MAX_SEEN_IDS = 512;

const CONNECTION_LABELS = {
    idle: 'Conexiune inactiva',
    connecting: 'Conectare in timp real...',
    connected: 'Conectat in timp real',
    reconnecting: 'Conexiune intrerupta. Reconectare...',
    paused: 'Conexiune suspendata',
    unauthorized: 'Stream SSE neautorizat. Reconectare...',
};

const CONNECTION_COLORS = {
    idle: '#64748b',
    connecting: '#b45309',
    connected: '#047857',
    reconnecting: '#b91c1c',
    paused: '#64748b',
    unauthorized: '#b91c1c',
};

export function RealtimeIndicator({ state }) {
    return (
        <Text
            accessibilityLiveRegion="polite"
            style={{
                color: CONNECTION_COLORS[state] || '#64748b',
                fontSize: 12,
                fontWeight: '600',
                marginBottom: 10,
            }}
        >
            {CONNECTION_LABELS[state] ||
                CONNECTION_LABELS.idle}
        </Text>
    );
}

export default function useNotificationStream(
    apiUrl,
    user,
    onSessionExpired
) {
    const [state, setState] = useState('idle');
    const [revision, setRevision] = useState(0);

    useEffect(() => {
        if (!user || user.role !== 'STAFF') {
            setState('idle');
            return;
        }

        let disposed = false;

        let foreground =
            AppState.currentState == null ||
            AppState.currentState === 'active';

        let controller = null;
        let retryTimer = null;
        let watchdog = null;
        let refreshTimer = null;

        let retryDelay = MIN_RETRY;
        let lastEventId = null;

        const seenIds = new Set();

        function clearRetry() {
            if (retryTimer !== null) {
                clearTimeout(retryTimer);
                retryTimer = null;
            }
        }

        function clearWatchdog() {
            if (watchdog !== null) {
                clearTimeout(watchdog);
                watchdog = null;
            }
        }

        function clearRefresh() {
            if (refreshTimer !== null) {
                clearTimeout(refreshTimer);
                refreshTimer = null;
            }
        }

        function stopConnection() {
            clearRetry();
            clearWatchdog();
            clearRefresh();

            const previous = controller;
            controller = null;

            if (previous) {
                previous.abort();
            }
        }

        function queueRefresh() {
            if (
                disposed ||
                !foreground ||
                refreshTimer !== null
            ) {
                return;
            }

            refreshTimer = setTimeout(() => {
                refreshTimer = null;

                if (!disposed && foreground) {
                    setRevision(value => value + 1);
                }
            }, 200);
        }

        function processEvent(block) {
            let id = null;
            let eventName = 'message';
            const dataLines = [];

            for (const line of block.split(/\r?\n/)) {
                if (!line || line.startsWith(':')) {
                    continue;
                }

                const separator = line.indexOf(':');

                const field = separator < 0
                    ? line
                    : line.slice(0, separator);

                let value = separator < 0
                    ? ''
                    : line.slice(separator + 1);

                if (value.startsWith(' ')) {
                    value = value.slice(1);
                }

                if (field === 'id') {
                    id = value;
                } else if (field === 'event') {
                    eventName = value;
                } else if (field === 'data') {
                    dataLines.push(value);
                }
            }

            // Comentariile connected / heartbeat nu
            // sunt notificari si nu modifica cursorul.
            if (
                !id ||
                !/^\d+$/.test(id) ||
                dataLines.length === 0
            ) {
                return;
            }

            if (seenIds.has(id)) {
                return;
            }

            seenIds.add(id);

            if (seenIds.size > MAX_SEEN_IDS) {
                const oldest = seenIds.values().next().value;
                seenIds.delete(oldest);
            }

            lastEventId = id;

            console.log(
                '[SSE] EVENIMENT:',
                eventName,
                'ID:',
                id
            );

            // Datele reale sunt reincarcate prin REST.
            // Payload-ul SSE nu modifica direct sarcinile.
            queueRefresh();
        }

        async function connect() {
            if (disposed || !foreground || controller) {
                return;
            }

            clearRetry();

            const current = new AbortController();
            controller = current;

            let reader = null;
            let terminal = false;
            let nextState = 'reconnecting';

            const isCurrent = () =>
                !disposed &&
                foreground &&
                controller === current;

            function armWatchdog() {
                clearWatchdog();

                watchdog = setTimeout(() => {
                    if (isCurrent()) {
                        console.log('[SSE] TIMEOUT');
                        current.abort();
                    }
                }, STREAM_TIMEOUT);
            }

            setState('connecting');

            try {
                const headers = {
                    Accept: 'text/event-stream',
                    'Cache-Control': 'no-cache',
                };

                if (lastEventId !== null) {
                    headers['Last-Event-ID'] = lastEventId;
                }

                armWatchdog();

                const response = await expoFetch(
                    `${apiUrl}/notifications/stream`,
                    {
                        method: 'GET',
                        credentials: 'include',
                        headers,
                        signal: current.signal,
                    }
                );

                if (!isCurrent()) {
                    return;
                }

                if (
                    response.status === 401 ||
                    response.status === 403
                ) {
                    nextState = 'unauthorized';

                    // Verificam sesiunea prin transportul REST
                    // deja validat, inainte de a deconecta userul.
                    armWatchdog();

                    const me = await fetch(
                        `${apiUrl}/auth/me`,
                        {
                            method: 'GET',
                            credentials: 'include',
                            signal: current.signal,
                        }
                    );

                    if (!isCurrent()) {
                        return;
                    }

                    if (me.status === 401) {
                        terminal = true;
                        onSessionExpired();
                        return;
                    }

                    throw new Error(
                        `Stream neautorizat: HTTP ${response.status}; REST /me: HTTP ${me.status}`
                    );
                }

                if (!response.ok) {
                    throw new Error(
                        `Stream HTTP ${response.status}`
                    );
                }

                const contentType =
                    response.headers.get('content-type') || '';

                if (!contentType.includes('text/event-stream')) {
                    throw new Error(
                        'Raspunsul nu este un stream SSE.'
                    );
                }

                if (
                    !response.body ||
                    typeof response.body.getReader !== 'function'
                ) {
                    throw new Error(
                        'Streaming indisponibil in acest client Expo.'
                    );
                }

                reader = response.body.getReader();

                const decoder = new TextDecoder('utf-8');

                let buffer = '';
                let connected = false;

                while (isCurrent()) {
                    const { done, value } = await reader.read();

                    if (!isCurrent() || done) {
                        break;
                    }

                    if (!value || value.length === 0) {
                        continue;
                    }

                    armWatchdog();

                    if (!connected) {
                        connected = true;
                        retryDelay = MIN_RETRY;

                        setState('connected');

                        console.log('[SSE] CONECTAT');

                        // Sincronizare REST la fiecare conectare,
                        // inclusiv dupa intreruperea retelei.
                        queueRefresh();
                    }

                    buffer += decoder.decode(
                        value,
                        { stream: true }
                    );

                    let separator;

                    while (
                        (separator = /\r?\n\r?\n/.exec(buffer))
                    ) {
                        const block = buffer.slice(
                            0,
                            separator.index
                        );

                        buffer = buffer.slice(
                            separator.index +
                            separator[0].length
                        );

                        processEvent(block);
                    }

                    if (buffer.length > 1048576) {
                        throw new Error(
                            'Buffer SSE prea mare.'
                        );
                    }
                }

            } catch (err) {
                if (isCurrent()) {
                    console.log(
                        '[SSE] CONEXIUNE:',
                        err.message || 'Intrerupta'
                    );
                }

            } finally {
                current.abort();

                if (reader) {
                    try {
                        reader.releaseLock();
                    } catch {
                        // Stream deja inchis.
                    }
                }

                if (controller === current) {
                    clearWatchdog();
                    controller = null;

                    if (
                        !disposed &&
                        foreground &&
                        !terminal
                    ) {
                        setState(nextState);

                        const delay = retryDelay;

                        retryDelay = Math.min(
                            retryDelay * 2,
                            MAX_RETRY
                        );

                        retryTimer = setTimeout(() => {
                            retryTimer = null;
                            connect();
                        }, delay);
                    }
                }
            }
        }

        const subscription = AppState.addEventListener(
            'change',
            nextState => {
                const nextForeground =
                    nextState === 'active';

                if (foreground === nextForeground) {
                    return;
                }

                foreground = nextForeground;

                if (!foreground) {
                    stopConnection();

                    if (!disposed) {
                        setState('paused');
                    }

                    return;
                }

                retryDelay = MIN_RETRY;

                connect();
            }
        );

        if (foreground) {
            connect();
        } else {
            setState('paused');
        }

        return () => {
            disposed = true;

            stopConnection();

            subscription.remove();

            seenIds.clear();
        };

    }, [apiUrl, user, onSessionExpired]);

    return { state, revision };
}
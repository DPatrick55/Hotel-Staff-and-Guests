import { RealtimeIndicator } from './useNotificationStream';
import React, { useEffect, useState } from 'react';

import {
    View,
    Text,
    FlatList,
    TouchableOpacity,
    ActivityIndicator,
    StyleSheet,
    StatusBar,
} from 'react-native';

const PAGE_SIZE = 20;

const TYPE_LABELS = {
    TASK_ASSIGNED: 'Sarcina noua atribuita',
    TASK_UPDATED: 'Sarcina actualizata',
    ROOM_DIRTY: 'Camera necesita curatenie',
    RESERVATION_CHANGED: 'Rezervare actualizata',
};

const STATUS_LABELS = {
    OPEN: 'Deschisa',
    IN_PROGRESS: 'In lucru',
    DONE: 'Finalizata',
    CANCELLED: 'Anulata',
};

function getPayload(item) {
    try {
        if (typeof item.payloadJson === 'string') {
            return JSON.parse(item.payloadJson) || {};
        }

        return item.payloadJson || {};
    } catch {
        return {};
    }
}

function getMessage(item) {
    const payload = getPayload(item);
    const taskId = payload.taskId ?? item.entityId;

    if (item.type === 'TASK_ASSIGNED') {
        return `Ti-a fost atribuita sarcina #${taskId}.`;
    }

    if (item.type === 'TASK_UPDATED') {
        const status =
            STATUS_LABELS[payload.status] ||
            payload.status ||
            'Actualizata';

        return `Sarcina #${taskId}: ${status}.`;
    }

    return `${item.entityType || 'Resursa'} #${item.entityId}`;
}

export default function NotificationsScreen({
    apiUrl,
    user,
    onBack,
    onSessionExpired,
    onOpenTask,
    realtimeRevision = 0,
    realtimeState = 'idle',
    listCache = null,
}) {
    const [items, setItems] = useState(
        () => listCache?.current?.items ?? []
    );
    const [total, setTotal] = useState(
        () => listCache?.current?.total ?? 0
    );
    const [page, setPage] = useState(
        () => listCache?.current?.page ?? 0
    );
    const [unread, setUnread] = useState(
        () => listCache?.current?.unread ?? false
    );
    const [loadedKey, setLoadedKey] = useState(
        () => listCache?.current?.key ?? null
    );
    const [refresh, setRefresh] = useState(0);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [markingId, setMarkingId] = useState(null);
    const [actionError, setActionError] = useState('');
    const [actionSuccess, setActionSuccess] = useState('');

    const queryKey = JSON.stringify([page, unread]);

    const hasSnapshot =
        loadedKey === queryKey &&
        realtimeState !== 'unauthorized';

    const connectionUnavailable =
        realtimeState !== 'connected';

    const controlsDisabled =
        loading ||
        markingId !== null ||
        connectionUnavailable ||
        Boolean(error) ||
        !hasSnapshot;

    function isNetworkFailure(err) {
        return /fetch failed|failed to fetch|network|offline|connection|timeout|timed out/i
            .test(String(err?.message || ''));
    }

    const totalPages = Math.max(
        1,
        Math.ceil(total / PAGE_SIZE)
    );

    useEffect(() => {
        let active = true;

        async function loadNotifications() {
            setLoading(true);
            setError('');

            try {
                const response = await fetch(
                    `${apiUrl}/notifications?unread=${unread}&page=${page}&size=${PAGE_SIZE}`,
                    {
                        method: 'GET',
                        credentials: 'include',
                        headers: {
                            Accept: 'application/json',
                        },
                    }
                );

                if (!active) {
                    return;
                }

                if (response.status === 401) {
                    onSessionExpired();
                    return;
                }

                if (response.status === 403) {
                    throw new Error(
                        'Nu ai acces la aceste notificari.'
                    );
                }

                if (!response.ok) {
                    throw new Error(
                        `Incarcare esuata: HTTP ${response.status}`
                    );
                }

                const data = await response.json();

                if (!active) {
                    return;
                }

                if (!Array.isArray(data.items)) {
                    throw new Error(
                        'Raspuns invalid de la server.'
                    );
                }

                const nextTotal = Number(data.total || 0);

                const lastPage = Math.max(
                    0,
                    Math.ceil(nextTotal / PAGE_SIZE) - 1
                );

                setTotal(nextTotal);

                if (page > lastPage) {
                    setPage(lastPage);
                    return;
                }

                setItems(data.items);
                setLoadedKey(queryKey);

                if (listCache) {
                    listCache.current = {
                        items: data.items,
                        total: nextTotal,
                        page,
                        unread,
                        key: queryKey
                    };
                }

                console.log(
                    '[NOTIFICATIONS] SYNC:',
                    data.items.length
                );

            } catch (err) {
                if (active) {
                    if (isNetworkFailure(err)) {
                        setError(
                            'Conexiune intrerupta. Serverul nu poate fi accesat.'
                        );
                        console.log('[NOTIFICATIONS] OFFLINE');
                    } else {
                        setItems([]);
                        setTotal(0);
                        setLoadedKey(null);

                        if (listCache) {
                            listCache.current = null;
                        }

                        setError(
                            err.message ||
                            'Notificarile nu au putut fi incarcate.'
                        );
                    }
                }
            } finally {
                if (active) {
                    setLoading(false);
                }
            }
        }

        loadNotifications();

        return () => {
            active = false;
        };

    }, [
        apiUrl,
        page,
        unread,
        refresh,
        realtimeRevision,
        onSessionExpired
    ]);

    function changeFilter(value) {
        if (controlsDisabled || value === unread) {
            return;
        }

        setItems([]);
        setLoadedKey(null);
        setTotal(0);
        setError('');
        setLoading(true);
        setPage(0);
        setUnread(value);
    }

    function changePage(value) {
        if (
            controlsDisabled ||
            value < 0 ||
            value >= totalPages ||
            value === page
        ) {
            return;
        }

        setItems([]);
        setLoadedKey(null);
        setError('');
        setLoading(true);
        setPage(value);
    }

    async function markAsRead(item) {
        if (
            controlsDisabled ||
            item.readAt != null
        ) {
            return;
        }

        setMarkingId(item.id);
        setActionError('');
        setActionSuccess('');

        try {
            // Obtinem tokenul CSRF al sesiunii curente.
            const csrfResponse = await fetch(
                `${apiUrl}/auth/csrf`,
                {
                    method: 'GET',
                    credentials: 'include',
                    headers: {
                        Accept: 'application/json',
                    },
                }
            );

            if (csrfResponse.status === 401) {
                onSessionExpired();
                return;
            }

            if (!csrfResponse.ok) {
                throw new Error(
                    `Token CSRF indisponibil: HTTP ${csrfResponse.status}`
                );
            }

            const csrf = await csrfResponse.json();

            if (!csrf.headerName || !csrf.token) {
                throw new Error(
                    'Token CSRF invalid.'
                );
            }

            // Marcam notificarea pe server.
            const response = await fetch(
                `${apiUrl}/notifications/${item.id}/read`,
                {
                    method: 'PATCH',
                    credentials: 'include',
                    headers: {
                        Accept: 'application/json',
                        [csrf.headerName]: csrf.token,
                    },
                }
            );

            if (response.status === 401) {
                onSessionExpired();
                return;
            }

            if (response.status === 403) {
                const meResponse = await fetch(
                    `${apiUrl}/auth/me`,
                    {
                        credentials: 'include',
                    }
                );

                if (meResponse.status === 401) {
                    onSessionExpired();
                    return;
                }

                throw new Error(
                    'Operatia nu este autorizata.'
                );
            }

            if (response.status === 404) {
                setRefresh(value => value + 1);

                throw new Error(
                    'Notificarea nu mai este disponibila.'
                );
            }

            if (response.status !== 204) {
                throw new Error(
                    `Citire neconfirmata: HTTP ${response.status}`
                );
            }

            // Succesul este confirmat numai dupa HTTP 204.
            setActionSuccess(
                `Notificarea #${item.id} a fost marcata drept citita.`
            );

            console.log(
                '[NOTIFICATIONS] READ:',
                item.id,
                'HTTP:',
                response.status
            );

            // Reincarcam datele reale de pe server.
            setLoading(true);
            setRefresh(value => value + 1);

        } catch (err) {
            if (isNetworkFailure(err)) {
                setActionError(
                    'Citirea nu a fost confirmata. Verifica notificarea dupa reconectare.'
                );
            } else {
                setActionError(
                    err.message || 'Citirea notificarii a esuat.'
                );
            }

            setLoading(true);
            setRefresh(value => value + 1);
        } finally {
            setMarkingId(null);
        }
    }

    function renderNotification({ item }) {
        const isUnread = item.readAt == null;

        const taskId = Number(item.entityId);

        const canOpenTask =
            item.entityType === 'TASK' &&
            Number.isSafeInteger(taskId) &&
            taskId > 0 &&
            typeof onOpenTask === 'function';

        return (
            <View
                style={[
                    styles.card,
                    isUnread && styles.unreadCard,
                ]}
            >
                <View style={styles.cardHeader}>
                    <Text style={styles.notificationId}>
                        Notificare #{item.id}
                    </Text>

                    <Text
                        style={[
                            styles.readBadge,
                            isUnread && styles.unreadBadge,
                        ]}
                    >
                        {isUnread ? 'Necitita' : 'Citita'}
                    </Text>
                </View>

                <Text style={styles.cardTitle}>
                    {TYPE_LABELS[item.type] || item.type}
                </Text>

                <Text style={styles.message}>
                    {getMessage(item)}
                </Text>

                {isUnread ? (
                    <TouchableOpacity
                        accessibilityRole="button"
                        disabled={controlsDisabled}
                        style={[
                            styles.markReadButton,
                            controlsDisabled &&
                                styles.disabled,
                        ]}
                        onPress={() => markAsRead(item)}
                    >
                        {markingId === item.id ? (
                            <ActivityIndicator
                                size="small"
                                color="#ffffff"
                            />
                        ) : (
                            <Text style={styles.markReadText}>
                                Marcheaza drept citita
                            </Text>
                        )}
                    </TouchableOpacity>
                ) : null}

                {canOpenTask ? (
                    <TouchableOpacity
                        accessibilityRole="button"
                        disabled={controlsDisabled}
                        style={[
                            styles.openTaskButton,
                            controlsDisabled &&
                                styles.disabled,
                        ]}
                        onPress={() => onOpenTask(taskId)}
                    >
                        <Text style={styles.openTaskText}>
                            Deschide sarcina
                        </Text>
                    </TouchableOpacity>
                ) : null}

                <Text style={styles.date}>
                    {item.createdAt
                        ? new Date(item.createdAt)
                            .toLocaleString('ro-RO')
                        : 'Data nespecificata'}
                </Text>
            </View>
        );
    }

    return (
        <View style={styles.container}>
            <StatusBar barStyle="dark-content" />
            <RealtimeIndicator state={realtimeState} />

            <TouchableOpacity onPress={onBack} disabled={markingId !== null}>
                <Text style={styles.back}>
                    Inapoi la dashboard
                </Text>
            </TouchableOpacity>

            <Text style={styles.title}>
                Notificari
            </Text>

            <Text style={styles.subtitle}>
                {user?.username || 'STAFF'}
            </Text>

            <View style={styles.toolbar}>
                <TouchableOpacity
                    disabled={controlsDisabled}
                    style={[
                        styles.filterButton,
                        !unread && styles.activeButton,
                    ]}
                    onPress={() => changeFilter(false)}
                >
                    <Text style={[
                        styles.filterText,
                        !unread && styles.activeText,
                    ]}>
                        Toate
                    </Text>
                </TouchableOpacity>

                <TouchableOpacity
                    disabled={controlsDisabled}
                    style={[
                        styles.filterButton,
                        unread && styles.activeButton,
                    ]}
                    onPress={() => changeFilter(true)}
                >
                    <Text style={[
                        styles.filterText,
                        unread && styles.activeText,
                    ]}>
                        Necitite
                    </Text>
                </TouchableOpacity>

                <TouchableOpacity
                    disabled={loading || markingId !== null}
                    style={[
                        styles.refreshButton,
                        loading && styles.disabled,
                    ]}
                    onPress={() => {
                        setLoading(true);
                        setRefresh(value => value + 1);
                    }}
                >
                    <Text style={styles.activeText}>
                        Reincarca
                    </Text>
                </TouchableOpacity>
            </View>

            <Text style={styles.counter}>
                {total} notificari
            </Text>

            {actionSuccess ? (
                <Text style={styles.actionSuccess}>
                    {actionSuccess}
                </Text>
            ) : null}

            {actionError ? (
                <Text style={styles.error}>
                    {actionError}
                </Text>
            ) : null}

            {error || connectionUnavailable ? (
                <Text style={styles.error}>
                    {error || 'Conexiune in curs de restabilire.'}
                    {hasSnapshot
                        ? ' Sunt afisate ultimele date incarcate.'
                        : ' Nu exista o lista memorata. Conecteaza-te pentru incarcare.'}
                </Text>
            ) : null}

            {loading && !hasSnapshot ? (
                <ActivityIndicator
                    size="large"
                    color="#3474eb"
                    style={{ marginVertical: 16 }}
                />
            ) : null}

            <FlatList
                style={{ flex: 1 }}
                data={hasSnapshot ? items : []}
                keyExtractor={item => String(item.id)}
                renderItem={renderNotification}
                showsVerticalScrollIndicator={false}
                contentContainerStyle={{
                    paddingBottom: 16,
                }}
                ListEmptyComponent={
                    !loading && !error && hasSnapshot ? (
                        <Text style={styles.empty}>
                            Nu exista notificari disponibile.
                        </Text>
                    ) : null
                }
            />

            <View style={styles.pagination}>
                <TouchableOpacity
                    disabled={controlsDisabled || page === 0}
                    style={[
                        styles.filterButton,
                        (controlsDisabled || page === 0) &&
                            styles.disabled,
                    ]}
                    onPress={() => changePage(page - 1)}
                >
                    <Text style={styles.filterText}>
                        Anterior
                    </Text>
                </TouchableOpacity>

                <Text style={styles.counter}>
                    {page + 1} / {totalPages}
                </Text>

                <TouchableOpacity
                    disabled={
                        controlsDisabled || page + 1 >= totalPages
                    }
                    style={[
                        styles.filterButton,
                        (controlsDisabled || page + 1 >= totalPages) &&
                            styles.disabled,
                    ]}
                    onPress={() => changePage(page + 1)}
                >
                    <Text style={styles.filterText}>
                        Urmator
                    </Text>
                </TouchableOpacity>
            </View>
        </View>
    );
}

const styles = StyleSheet.create({
    container: {
        flex: 1,
        backgroundColor: '#f1f5f9',
        paddingHorizontal: 20,
        paddingTop: 65,
        paddingBottom: 28,
    },
    back: {
        color: '#3474eb',
        fontSize: 15,
        fontWeight: '600',
        marginBottom: 16,
    },
    title: {
        color: '#172337',
        fontSize: 28,
        fontWeight: '700',
    },
    subtitle: {
        color: '#64748b',
        fontSize: 14,
        marginTop: 4,
        marginBottom: 22,
    },
    toolbar: {
        flexDirection: 'row',
        flexWrap: 'wrap',
        alignItems: 'center',
        gap: 8,
        marginBottom: 12,
    },
    filterButton: {
        paddingVertical: 10,
        paddingHorizontal: 13,
        borderRadius: 9,
        borderWidth: 1,
        borderColor: '#dbe3ef',
        backgroundColor: '#ffffff',
    },
    activeButton: {
        backgroundColor: '#3474eb',
        borderColor: '#3474eb',
    },
    filterText: {
        color: '#475569',
        fontSize: 13,
        fontWeight: '600',
    },
    activeText: {
        color: '#ffffff',
        fontSize: 13,
        fontWeight: '600',
    },
    refreshButton: {
        backgroundColor: '#172337',
        borderRadius: 9,
        paddingVertical: 11,
        paddingHorizontal: 13,
    },
    counter: {
        color: '#64748b',
        fontSize: 13,
        marginBottom: 12,
    },
    card: {
        backgroundColor: '#ffffff',
        borderColor: '#dbe3ef',
        borderWidth: 1,
        borderRadius: 14,
        padding: 16,
        marginBottom: 12,
    },
    unreadCard: {
        borderLeftWidth: 4,
        borderLeftColor: '#3474eb',
    },
    cardHeader: {
        flexDirection: 'row',
        justifyContent: 'space-between',
        alignItems: 'center',
        marginBottom: 10,
    },
    notificationId: {
        fontSize: 12,
        color: '#64748b',
    },
    readBadge: {
        fontSize: 11,
        color: '#475569',
        backgroundColor: '#e2e8f0',
        paddingHorizontal: 8,
        paddingVertical: 5,
        borderRadius: 6,
    },
    unreadBadge: {
        color: '#1d4ed8',
        backgroundColor: '#dbeafe',
    },
    cardTitle: {
        fontSize: 17,
        color: '#172337',
        fontWeight: '700',
        marginBottom: 8,
    },
    message: {
        color: '#475569',
        fontSize: 14,
        lineHeight: 21,
    },
    date: {
        color: '#64748b',
        fontSize: 12,
        marginTop: 12,
    },
    empty: {
        textAlign: 'center',
        color: '#64748b',
        paddingVertical: 35,
    },
    error: {
        color: '#b91c1c',
        backgroundColor: '#fee2e2',
        borderRadius: 10,
        padding: 12,
        marginBottom: 12,
    },
    pagination: {
        flexDirection: 'row',
        justifyContent: 'space-between',
        alignItems: 'center',
        paddingTop: 10,
    },
    openTaskButton: {
        backgroundColor: '#172337',
        borderRadius: 9,
        paddingVertical: 11,
        paddingHorizontal: 14,
        marginTop: 10,
        alignItems: 'center',
    },
    openTaskText: {
        color: '#ffffff',
        fontSize: 13,
        fontWeight: '600',
    },
    markReadButton: {
        backgroundColor: '#3474eb',
        borderRadius: 9,
        paddingVertical: 11,
        paddingHorizontal: 14,
        marginTop: 14,
        alignItems: 'center',
    },
    markReadText: {
        color: '#ffffff',
        fontSize: 13,
        fontWeight: '600',
    },
    actionSuccess: {
        color: '#047857',
        backgroundColor: '#dcfce7',
        borderRadius: 9,
        padding: 12,
        marginBottom: 12,
        fontSize: 13,
    },
    disabled: {
        opacity: 0.45,
    },
});
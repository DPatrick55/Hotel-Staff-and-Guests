import { RealtimeIndicator } from './useNotificationStream';

import React, { useEffect, useState } from 'react';
import {
    View,
    Text,
    FlatList,
    ScrollView,
    TouchableOpacity,
    ActivityIndicator,
    StyleSheet,
    StatusBar,
} from 'react-native';

const STATUS_LABELS = {
    OPEN: 'Deschisa',
    IN_PROGRESS: 'In lucru',
    DONE: 'Finalizata',
    CANCELLED: 'Anulata',
};

const TYPE_LABELS = {
    CLEANING: 'Curatenie',
    MAINTENANCE: 'Mentenanta',
    GUEST_SERVICE: 'Servicii oaspeti',
};

const PRIORITY_LABELS = {
    LOW: 'Scazuta',
    NORMAL: 'Normala',
    HIGH: 'Ridicata',
};

const STATUS_COLORS = {
    OPEN: '#7c3aed',
    IN_PROGRESS: '#d97706',
    DONE: '#059669',
    CANCELLED: '#dc2626',
};

const PAGE_SIZE = 20;

const STATUS_FILTERS = [
    { value: 'ALL', label: 'Toate' },
    { value: 'OPEN', label: 'Deschise' },
    { value: 'IN_PROGRESS', label: 'In lucru' },
    { value: 'DONE', label: 'Finalizate' },
    { value: 'CANCELLED', label: 'Anulate' },
];

const PRIORITY_FILTERS = [
    { value: 'ALL', label: 'Toate' },
    { value: 'LOW', label: 'Scazuta' },
    { value: 'NORMAL', label: 'Normala' },
    { value: 'HIGH', label: 'Ridicata' },
];

export default function TasksScreen({
    apiUrl,
    user,
    onBack,
    onSessionExpired,
    realtimeRevision = 0,
    realtimeState = 'idle',
    initialDetailId = null,
    listCache = null,
}) {
    const [tasks, setTasks] = useState(
        () => listCache?.current?.items ?? []
    );

    const [total, setTotal] = useState(
        () => listCache?.current?.total ?? 0
    );

    const [page, setPage] = useState(
        () => listCache?.current?.page ?? 0
    );

    const [statusFilter, setStatusFilter] = useState(
        () => listCache?.current?.statusFilter ?? 'OPEN'
    );

    const [priorityFilter, setPriorityFilter] = useState(
        () => listCache?.current?.priorityFilter ?? 'ALL'
    );
    const [refresh, setRefresh] = useState(0);

    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    const [updating, setUpdating] = useState(false);
    const [actionError, setActionError] = useState('');
    const [success, setSuccess] = useState('');

    const [detailId, setDetailId] = useState(initialDetailId);
    const [cancelConfirmation, setCancelConfirmation] = useState(null);
    const [detail, setDetail] = useState(null);
    const [detailLoading, setDetailLoading] = useState(
        initialDetailId !== null
    );
    const [detailError, setDetailError] = useState('');
    const [lastLoadedQuery, setLastLoadedQuery] = useState(
        () => listCache?.current?.key ?? null
    );
    const [networkFailed, setNetworkFailed] = useState(false);

    const queryKey = JSON.stringify([
        page,
        statusFilter,
        priorityFilter
    ]);

    const connectionUnavailable =
        realtimeState !== 'connected';

    const hasList =
        lastLoadedQuery === queryKey &&
        realtimeState !== 'unauthorized';

    const hasDetail =
        detail !== null &&
        detail.id === detailId &&
        realtimeState !== 'unauthorized';

    const showCached =
        hasList &&
        (networkFailed || connectionUnavailable);

    const listControlsDisabled =
        updating ||
        loading ||
        networkFailed ||
        connectionUnavailable;

    const taskActionsDisabled =
        listControlsDisabled ||
        Boolean(error) ||
        (
            detailId !== null
                ? detailLoading ||
                  Boolean(detailError) ||
                  !hasDetail
                : !hasList
        );

    function isNetworkFailure(err) {
        return /fetch failed|failed to fetch|network request failed|network error|offline|connection|timed out|timeout/i
            .test(String(err?.message || ''));
    }

    useEffect(() => {
        let active = true;

        async function loadTasks() {
            setLoading(true);
            setError('');

            try {
                let url = `${apiUrl}/tasks?page=${page}&size=${PAGE_SIZE}`;

                if (statusFilter !== 'ALL') {
                    url += `&status=${encodeURIComponent(statusFilter)}`;
                }

                if (priorityFilter !== 'ALL') {
                    url += `&priority=${encodeURIComponent(priorityFilter)}`;
                }

                const response = await fetch(
                    url,
                    {
                        method: 'GET',
                        credentials: 'include',
                        headers: {
                            Accept: 'application/json',
                        },
                    }
                );

                if (response.status === 401) {
                    if (active) {
                        onSessionExpired();
                    }
                    return;
                }

                if (!response.ok) {
                    throw new Error(`Eroare HTTP ${response.status}`);
                }

                const data = await response.json();

                if (active) {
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

                    const nextItems = data.items || [];

                    setLastLoadedQuery(queryKey);
                    setNetworkFailed(false);
                    setTasks(nextItems);

                    if (listCache) {
                        listCache.current = {
                            key: queryKey,
                            items: nextItems,
                            total: nextTotal,
                            page,
                            statusFilter,
                            priorityFilter
                        };
                    }

                    console.log(
                        '[TASKS] SYNC:',
                        nextItems.length
                    );
                }
            } catch (err) {
                if (active) {
                    const message = String(
                        err?.message || ''
                    );

                    const isNetworkError =
                        isNetworkFailure(err);

                    setNetworkFailed(isNetworkError);

                    if (isNetworkError) {
                        console.log(
                            '[TASKS] OFFLINE: cache=',
                            lastLoadedQuery === queryKey
                        );

                        setError(
                            'Conexiune intrerupta. Serverul nu poate fi accesat.'
                        );

                        // Pastram ultima lista incarcata
                        // daca filtrele si pagina coincid.
                        if (lastLoadedQuery !== queryKey) {
                            setTasks([]);
                            setTotal(0);
                            setLastLoadedQuery(null);
                        }

                    } else {
                        setError(
                            message ||
                            'Sarcinile nu au putut fi incarcate.'
                        );

                        // Datele nu se pastreaza
                        // dupa o eroare HTTP.
                        if (listCache) {
                            listCache.current = null;
                        }

                        setTasks([]);
                        setTotal(0);
                        setLastLoadedQuery(null);
                    }
                }
            } finally {
                if (active) {
                    setLoading(false);
                }
            }
        }

        loadTasks();

        return () => {
            active = false;
        };
    }, [
        apiUrl,
        page,
        refresh,
        statusFilter,
        priorityFilter,
        realtimeRevision,
        onSessionExpired
    ]);

    useEffect(() => {
        if (detailId === null) {
            return;
        }

        let active = true;

        async function loadDetail() {
            setDetailLoading(true);
            setDetailError('');

            // Nu stergem detaliile inainte de refresh.

            try {
                const response = await fetch(
                    `${apiUrl}/tasks/${detailId}`,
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

                if (response.status === 404 ||
                    response.status === 403) {
                    throw new Error(
                        'Sarcina nu mai este disponibila sau nu iti mai este atribuita.'
                    );
                }

                if (!response.ok) {
                    throw new Error(
                        `Incarcare esuata: HTTP ${response.status}`
                    );
                }

                const data = await response.json();

                if (active) {
                    setDetail(data);
                }
            } catch (err) {
                if (active) {
                    if (isNetworkFailure(err)) {
                        console.log('[TASKS] DETAIL OFFLINE');

                        setDetailError(
                            'Conexiune intrerupta. Detaliile nu pot fi actualizate.'
                        );
                    } else {
                        // La 403, 404 sau alte erori HTTP,
                        // nu pastram detaliile vechi.
                        setDetail(null);

                        setDetailError(
                            err.message ||
                            'Detaliile nu au putut fi incarcate.'
                        );
                    }
                }
            } finally {
                if (active) {
                    setDetailLoading(false);
                }
            }
        }

        loadDetail();

        return () => {
            active = false;
        };
    }, [
        apiUrl,
        detailId,
        refresh,
        realtimeRevision,
        onSessionExpired
    ]);

    function openTaskDetail(item) {
        setSuccess('');
        setActionError('');
        setDetailError('');
        setDetail(null);
        setDetailLoading(true);
        setDetailId(item.id);
    }

    function closeTaskDetail() {
        if (updating) {
            return;
        }

        if (initialDetailId !== null) {
            onBack();
            return;
        }
        setDetailId(null);
        setDetail(null);
        setDetailError('');
        setDetailLoading(false);
        setSuccess('');
        setActionError('');
    }

    function formatTaskDate(value) {
        return value
            ? new Date(value).toLocaleString('ro-RO')
            : 'Nespecificat';
    }

    function canCancelTask(item) {
        return user?.role === 'STAFF' &&
            item.assignedToId === user.employeeId &&
            item.status === 'OPEN' &&
            item.sourceReservationId == null;
    }

    async function updateTaskStatus(item, newStatus) {
        if (taskActionsDisabled || (newStatus === 'CANCELLED' && !canCancelTask(item))) {
            return;
        }

        setCancelConfirmation(null);
        setUpdating(true);
        setActionError('');
        setSuccess('');

        try {
            const csrfResponse = await fetch(
                `${apiUrl}/auth/csrf`,
                {
                    method: 'GET',
                    credentials: 'include',
                }
            );

            if (csrfResponse.status === 401) {
                onSessionExpired();
                return;
            }

            if (!csrfResponse.ok) {
                throw new Error(
                    'Nu s-a putut obtine tokenul CSRF.'
                );
            }

            const csrf = await csrfResponse.json();

            const response = await fetch(
                `${apiUrl}/tasks/${item.id}/status`,
                {
                    method: 'POST',
                    credentials: 'include',
                    headers: {
                        'Content-Type': 'application/json',
                        [csrf.headerName]: csrf.token,
                    },
                    body: JSON.stringify({
                        status: newStatus,
                        expectedVersion: item.version,
                    }),
                }
            );

            if (response.status === 401) {
                onSessionExpired();
                return;
            }

            if (response.status === 403) {
                throw new Error(
                    'Nu ai permisiunea de a modifica aceasta sarcina.'
                );
            }

            if (response.status === 409) {
                setLoading(true);
                setRefresh(value => value + 1);

                throw new Error(
                    'Sarcina a fost modificata. Lista este reincarcata.'
                );
            }

            if (!response.ok) {
                let message =
                    `Actualizare esuata: HTTP ${response.status}`;

                try {
                    const data = await response.json();

                    if (typeof data.message === 'string') {
                        message = data.message;
                    }
                } catch {
                    // Pastram mesajul HTTP daca raspunsul nu este JSON.
                }

                throw new Error(message);
            }

            setSuccess(
                `Sarcina #${item.id} a fost actualizata cu succes.`
            );

            setLoading(true);
            setRefresh(value => value + 1);

        } catch (err) {
            if (isNetworkFailure(err)) {
                setNetworkFailed(true);

                setActionError(
                    'Conexiune intrerupta. Rezultatul actualizarii nu a fost confirmat. Verifica sarcina dupa reconectare.'
                );

                // Reincarcam datele, nu retrimitem POST.
                setRefresh(value => value + 1);
            } else {
                setActionError(
                    err.message || 'Actualizarea sarcinii a esuat.'
                );
            }
        } finally {
            setUpdating(false);
        }
    }

    function renderFilterGroup(label, options, selected, setter) {
        return (
            <View style={styles.filterGroup}>
                <Text style={styles.filterLabel}>
                    {label}
                </Text>

                <View style={styles.filterRow}>
                    {options.map(option => (
                        <TouchableOpacity
                            key={option.value}
                            accessibilityRole="button"
                            accessibilityState={{
                                selected: selected === option.value,
                                disabled: listControlsDisabled
                            }}
                            disabled={listControlsDisabled}
                            style={[
                                styles.filterButton,
                                selected === option.value &&
                                    styles.filterButtonActive,
                                listControlsDisabled && styles.disabled
                            ]}
                            onPress={() => {
                                if (selected === option.value) {
                                    return;
                                }

                                setPage(0);
                                setSuccess('');
                                setActionError('');
                                setter(option.value);
                            }}
                        >
                            <Text
                                style={[
                                    styles.filterText,
                                    selected === option.value &&
                                        styles.filterTextActive
                                ]}
                            >
                                {option.label}
                            </Text>
                        </TouchableOpacity>
                    ))}
                </View>
            </View>
        );
    }

    function renderTask({ item }) {
        return (
            <View style={styles.card}>
                <View style={styles.cardHeader}>
                    <Text style={styles.taskId}>
                        Sarcina #{item.id}
                    </Text>

                    <Text
                        style={[
                            styles.status,
                            {
                                color:
                                    STATUS_COLORS[item.status] ||
                                    '#475569',
                            },
                        ]}
                    >
                        {STATUS_LABELS[item.status] || item.status}
                    </Text>
                </View>

                <Text style={styles.taskTitle}>
                    {item.title}
                </Text>

                {item.description ? (
                    <Text style={styles.description}>
                        {item.description}
                    </Text>
                ) : null}

                <View style={styles.divider} />

                <Text style={styles.info}>
                    ID camera: {item.roomId}
                </Text>

                <Text style={styles.info}>
                    Tip: {TYPE_LABELS[item.type] || item.type}
                </Text>

                <Text style={styles.info}>
                    Prioritate: {
                    PRIORITY_LABELS[item.priority] ||
                    item.priority
                }
                </Text>

                <Text style={styles.info}>
                    Termen: {
                    item.dueAt
                        ? new Date(item.dueAt)
                            .toLocaleString('ro-RO')
                        : 'Nespecificat'
                }
                </Text>

                <Text style={styles.version}>
                    Versiune: {item.version}
                </Text>

                {detailId !== null ? (
                    <>
                        <View style={styles.divider} />

                        <Text style={styles.info}>
                            Departament: {item.department || 'Nespecificat'}
                        </Text>

                        <Text style={styles.info}>
                            ID responsabil: {item.assignedToId ?? 'Neatribuita'}
                        </Text>

                        <Text style={styles.info}>
                            Creata la: {formatTaskDate(item.createdAt)}
                        </Text>

                        <Text style={styles.info}>
                            Finalizata la: {
                                item.completedAt
                                    ? formatTaskDate(item.completedAt)
                                    : 'Nefinalizata'
                            }
                        </Text>

                        {item.sourceReservationId != null && (
                            <Text style={styles.info}>
                                Rezervare sursa: #{item.sourceReservationId}
                            </Text>
                        )}
                    </>
                ) : (
                    <TouchableOpacity
                        accessibilityRole="button"
                        style={[
                            styles.refreshButton,
                            { marginTop: 14, alignItems: 'center' },
                            taskActionsDisabled && styles.disabled
                        ]}
                        disabled={taskActionsDisabled}
                        onPress={() => openTaskDetail(item)}
                    >
                        <Text style={styles.refreshText}>
                            Vezi detalii
                        </Text>
                    </TouchableOpacity>
                )}

                {user?.role === 'STAFF' &&
                    item.status === 'OPEN' && (
                        <TouchableOpacity
                            style={[
                                styles.actionButton,
                                taskActionsDisabled && styles.disabled,
                            ]}
                            disabled={taskActionsDisabled}
                            onPress={() =>
                                updateTaskStatus(
                                    item,
                                    'IN_PROGRESS'
                                )
                            }
                        >
                            <Text style={styles.actionButtonText}>
                                {updating
                                    ? 'Se proceseaza...'
                                    : 'Incepe sarcina'}
                            </Text>
                        </TouchableOpacity>
                    )}

                {canCancelTask(item) && (
                    cancelConfirmation?.id === item.id &&
                    cancelConfirmation?.version === item.version ? (
                        <View>
                            <Text style={styles.actionConfirmation}>
                                Confirmi anularea sarcinii #{item.id}?
                            </Text>
                            <TouchableOpacity
                                style={[
                                    styles.actionButton,
                                    styles.cancelButton,
                                    taskActionsDisabled && styles.disabled,
                                ]}
                                disabled={taskActionsDisabled}
                                onPress={() => updateTaskStatus(item, 'CANCELLED')}
                            >
                                <Text style={styles.actionButtonText}>Confirmă anularea</Text>
                            </TouchableOpacity>
                            <TouchableOpacity
                                style={styles.actionButton}
                                onPress={() => setCancelConfirmation(null)}
                            >
                                <Text style={styles.actionButtonText}>Păstrează sarcina</Text>
                            </TouchableOpacity>
                        </View>
                    ) : (
                        <TouchableOpacity
                            style={[
                                styles.actionButton,
                                styles.cancelButton,
                                taskActionsDisabled && styles.disabled,
                            ]}
                            disabled={taskActionsDisabled}
                            onPress={() => setCancelConfirmation({ id: item.id, version: item.version })}
                        >
                            <Text style={styles.actionButtonText}>Anulează sarcina</Text>
                        </TouchableOpacity>
                    )
                )}

                {user?.role === 'STAFF' &&
                    item.status === 'IN_PROGRESS' && (
                        <TouchableOpacity
                            style={[
                                styles.actionButton,
                                styles.completeButton,
                                taskActionsDisabled && styles.disabled,
                            ]}
                            disabled={taskActionsDisabled}
                            onPress={() =>
                                updateTaskStatus(item, 'DONE')
                            }
                        >
                            <Text style={styles.actionButtonText}>
                                {updating
                                    ? 'Se proceseaza...'
                                    : 'Finalizeaza sarcina'}
                            </Text>
                        </TouchableOpacity>
                    )}
            </View>
        );
    }

    if (detailId !== null) {
        return (
            <View style={styles.container}>
                <StatusBar barStyle="dark-content" />
            <RealtimeIndicator state={realtimeState} />

                <TouchableOpacity
                    onPress={closeTaskDetail}
                    disabled={updating}
                >
                    <Text style={styles.back}>
                        {initialDetailId !== null ? 'Inapoi la notificari' : 'Inapoi la sarcini'}
                    </Text>
                </TouchableOpacity>

                <Text style={styles.title}>
                    Detalii sarcina
                </Text>

                <Text style={styles.subtitle}>
                    Hotel Staff & Guests
                </Text>

                <View style={styles.toolbar}>
                    <Text style={styles.counter}>
                        Sarcina #{detailId}
                    </Text>

                    <TouchableOpacity
                        style={[
                            styles.refreshButton,
                            (detailLoading || updating) &&
                                styles.disabled
                        ]}
                        disabled={detailLoading || updating}
                        onPress={() => {
                            setSuccess('');
                            setActionError('');
                            setDetailLoading(true);
                            setRefresh(value => value + 1);
                        }}
                    >
                        <Text style={styles.refreshText}>
                            Reincarca
                        </Text>
                    </TouchableOpacity>
                </View>

                {success ? (
                    <Text style={styles.success}>{success}</Text>
                ) : null}

                {actionError ? (
                    <Text style={styles.error}>{actionError}</Text>
                ) : null}

                {detailError || (hasDetail && connectionUnavailable) ? (
                    <Text style={styles.error}>
                        {detailError || 'Conexiune in curs de restabilire.'}
                        {hasDetail
                            ? ' Sunt afisate ultimele detalii disponibile.'
                            : ''}
                    </Text>
                ) : null}

                {detailLoading && !hasDetail ? (
                    <ActivityIndicator
                        size="large"
                        color="#3474eb"
                        style={{ marginTop: 40 }}
                    />
                ) : hasDetail ? (
                    <ScrollView
                        showsVerticalScrollIndicator={false}
                        contentContainerStyle={{
                            paddingBottom: 20,
                        }}
                    >
                        {renderTask({ item: detail })}
                    </ScrollView>
                ) : null}
            </View>
        );
    }

    return (
        <View style={styles.container}>
            <StatusBar barStyle="dark-content" />
            <RealtimeIndicator state={realtimeState} />

            <TouchableOpacity
                onPress={onBack}
                disabled={updating}
            >
                <Text style={styles.back}>
                    ← Dashboard
                </Text>
            </TouchableOpacity>

            <Text style={styles.title}>
                Sarcini
            </Text>

            <Text style={styles.subtitle}>
                Hotel Staff & Guests
            </Text>

            {renderFilterGroup(
                'Stare',
                STATUS_FILTERS,
                statusFilter,
                setStatusFilter
            )}

            {renderFilterGroup(
                'Prioritate',
                PRIORITY_FILTERS,
                priorityFilter,
                setPriorityFilter
            )}

            <View style={styles.toolbar}>
                <Text style={styles.counter}>
                    {total} sarcini
                </Text>

                <TouchableOpacity
                    style={[
                        styles.refreshButton,
                        (loading || updating) && styles.disabled,
                    ]}
                    onPress={() => {
                        setSuccess('');
                        setActionError('');
                        setRefresh(value => value + 1);
                    }}
                    disabled={loading || updating}
                >
                    <Text style={styles.refreshText}>
                        Reincarca
                    </Text>
                </TouchableOpacity>
            </View>

            {success ? (
                <Text style={styles.success}>
                    {success}
                </Text>
            ) : null}

            {actionError ? (
                <Text style={styles.error}>
                    {actionError}
                </Text>
            ) : null}

            {error || showCached ? (
                <Text style={styles.error}>
                    {error || 'Conexiune in curs de restabilire.'}
                    {showCached
                        ? ' Sunt afisate ultimele date disponibile.'
                        : ''}
                </Text>
            ) : null}

            {loading && !hasList ? (
                <ActivityIndicator
                    size="large"
                    color="#3474eb"
                    style={{ marginTop: 40 }}
                />
            ) : !hasList ? null : (
                <FlatList
                    data={tasks}
                    keyExtractor={item => String(item.id)}
                    renderItem={renderTask}
                    showsVerticalScrollIndicator={false}

                    ListEmptyComponent={
                        <View style={styles.card}>
                            <Text style={styles.info}>
                                Nu exista sarcini pentru filtrele selectate.
                            </Text>
                        </View>
                    }

                    ListFooterComponent={
                        total > PAGE_SIZE ? (
                            <View style={styles.toolbar}>
                                <TouchableOpacity
                                    disabled={
                                        page === 0 || listControlsDisabled
                                    }
                                    onPress={() =>
                                        setPage(p => p - 1)
                                    }
                                >
                                    <Text
                                        style={[
                                            styles.back,
                                            (page === 0 || listControlsDisabled) &&
                                            styles.disabled,
                                        ]}
                                    >
                                        Anterior
                                    </Text>
                                </TouchableOpacity>

                                <Text style={styles.info}>
                                    Pagina {page + 1}
                                </Text>

                                <TouchableOpacity
                                    disabled={
                                        (page + 1) * PAGE_SIZE >= total ||
                                        listControlsDisabled
                                    }
                                    onPress={() =>
                                        setPage(p => p + 1)
                                    }
                                >
                                    <Text
                                        style={[
                                            styles.back,
                                            (
                                                (page + 1) * PAGE_SIZE >= total ||
                                                listControlsDisabled
                                            ) && styles.disabled,
                                        ]}
                                    >
                                        Urmator
                                    </Text>
                                </TouchableOpacity>
                            </View>
                        ) : null
                    }
                />
            )}
        </View>
    );
}

const styles = StyleSheet.create({
    container: {
        flex: 1,
        backgroundColor: '#f1f5f9',
        paddingTop: 80,
        paddingHorizontal: 20,
        paddingBottom: 30,
    },

    back: {
        color: '#3474eb',
        fontSize: 15,
        fontWeight: '600',
        marginBottom: 14,
    },

    title: {
        color: '#172337',
        fontSize: 32,
        fontWeight: 'bold',
    },

    subtitle: {
        color: '#64748b',
        marginTop: 6,
        marginBottom: 22,
    },

    filterGroup: {
        marginBottom: 12,
    },

    filterLabel: {
        color: '#334155',
        fontSize: 13,
        fontWeight: '600',
        marginBottom: 8,
    },

    filterRow: {
        flexDirection: 'row',
        flexWrap: 'wrap',
        gap: 6,
    },

    filterButton: {
        backgroundColor: '#ffffff',
        borderWidth: 1,
        borderColor: '#dbe3ef',
        borderRadius: 9,
        paddingVertical: 8,
        paddingHorizontal: 10,
    },

    filterButtonActive: {
        backgroundColor: '#3474eb',
        borderColor: '#3474eb',
    },

    filterText: {
        color: '#475569',
        fontSize: 12,
        fontWeight: '600',
    },

    filterTextActive: {
        color: '#ffffff',
    },

    toolbar: {
        flexDirection: 'row',
        alignItems: 'center',
        justifyContent: 'space-between',
        marginBottom: 18,
    },

    counter: {
        fontWeight: '600',
        color: '#475569',
    },

    refreshButton: {
        backgroundColor: '#e2e8f0',
        padding: 12,
        borderRadius: 10,
    },

    refreshText: {
        color: '#172337',
        fontWeight: '600',
    },

    card: {
        backgroundColor: '#ffffff',
        padding: 20,
        borderRadius: 16,
        marginBottom: 14,
        borderWidth: 1,
        borderColor: '#e2e8f0',
    },

    cardHeader: {
        flexDirection: 'row',
        justifyContent: 'space-between',
        marginBottom: 12,
    },

    taskId: {
        color: '#64748b',
        fontSize: 13,
    },

    status: {
        fontSize: 13,
        fontWeight: 'bold',
    },

    taskTitle: {
        color: '#172337',
        fontSize: 19,
        fontWeight: 'bold',
        marginBottom: 10,
    },

    description: {
        color: '#475569',
        fontSize: 14,
        lineHeight: 21,
    },

    divider: {
        height: 1,
        backgroundColor: '#e2e8f0',
        marginVertical: 14,
    },

    info: {
        fontSize: 14,
        color: '#475569',
        marginBottom: 7,
    },

    version: {
        fontSize: 12,
        color: '#94a3b8',
        marginTop: 4,
    },

    actionButton: {
        backgroundColor: '#3474eb',
        padding: 14,
        borderRadius: 10,
        alignItems: 'center',
        marginTop: 14,
    },

    actionConfirmation: {
        color: '#e2e8f0',
        marginTop: 14,
    },

    cancelButton: {
        backgroundColor: '#b91c1c',
    },

    completeButton: {
        backgroundColor: '#059669',
    },

    actionButtonText: {
        color: '#ffffff',
        fontSize: 15,
        fontWeight: 'bold',
    },

    disabled: {
        opacity: 0.5,
    },

    success: {
        color: '#047857',
        backgroundColor: '#dcfce7',
        padding: 14,
        borderRadius: 10,
        marginBottom: 14,
    },

    error: {
        color: '#b91c1c',
        backgroundColor: '#fee2e2',
        padding: 15,
        borderRadius: 10,
        marginBottom: 14,
    },
});

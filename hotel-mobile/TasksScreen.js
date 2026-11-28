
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

export default function TasksScreen({ apiUrl, user, onBack }) {
    const [tasks, setTasks] = useState([]);
    const [total, setTotal] = useState(0);
    const [page, setPage] = useState(0);
    const [refresh, setRefresh] = useState(0);

    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');

    const [updating, setUpdating] = useState(false);
    const [actionError, setActionError] = useState('');
    const [success, setSuccess] = useState('');

    useEffect(() => {
        let active = true;

        async function loadTasks() {
            setLoading(true);
            setError('');

            try {
                const response = await fetch(
                    `${apiUrl}/tasks?page=${page}&size=${PAGE_SIZE}`,
                    {
                        method: 'GET',
                        credentials: 'include',
                        headers: {
                            Accept: 'application/json',
                        },
                    }
                );

                if (response.status === 401) {
                    throw new Error(
                        'Sesiunea a expirat. Autentifica-te din nou.'
                    );
                }

                if (!response.ok) {
                    throw new Error(`Eroare HTTP ${response.status}`);
                }

                const data = await response.json();

                if (active) {
                    setTasks(data.items || []);
                    setTotal(Number(data.total || 0));
                }
            } catch (err) {
                if (active) {
                    setError(err.message);
                    setTasks([]);
                    setTotal(0);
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
    }, [apiUrl, page, refresh]);

    async function updateTaskStatus(item, newStatus) {
        if (updating || loading) {
            return;
        }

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
                throw new Error(
                    'Sesiunea a expirat. Autentifica-te din nou.'
                );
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
            setActionError(
                err.message || 'Actualizarea sarcinii a esuat.'
            );
        } finally {
            setUpdating(false);
        }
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

                {user?.role === 'STAFF' &&
                    item.status === 'OPEN' && (
                        <TouchableOpacity
                            style={[
                                styles.actionButton,
                                (updating || loading) &&
                                styles.disabled,
                            ]}
                            disabled={updating || loading}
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

                {user?.role === 'STAFF' &&
                    item.status === 'IN_PROGRESS' && (
                        <TouchableOpacity
                            style={[
                                styles.actionButton,
                                styles.completeButton,
                                (updating || loading) &&
                                styles.disabled,
                            ]}
                            disabled={updating || loading}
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

    return (
        <View style={styles.container}>
            <StatusBar barStyle="dark-content" />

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

            {loading ? (
                <ActivityIndicator
                    size="large"
                    color="#3474eb"
                    style={{ marginTop: 40 }}
                />
            ) : error ? (
                <Text style={styles.error}>
                    {error}
                </Text>
            ) : (
                <FlatList
                    data={tasks}
                    keyExtractor={item => String(item.id)}
                    renderItem={renderTask}
                    showsVerticalScrollIndicator={false}

                    ListEmptyComponent={
                        <View style={styles.card}>
                            <Text style={styles.info}>
                                Nu exista sarcini disponibile.
                            </Text>
                        </View>
                    }

                    ListFooterComponent={
                        total > PAGE_SIZE ? (
                            <View style={styles.toolbar}>
                                <TouchableOpacity
                                    disabled={
                                        page === 0 || updating
                                    }
                                    onPress={() =>
                                        setPage(p => p - 1)
                                    }
                                >
                                    <Text
                                        style={[
                                            styles.back,
                                            (page === 0 || updating) &&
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
                                        updating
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
                                                updating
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

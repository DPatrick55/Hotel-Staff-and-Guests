
import React, { useState } from 'react';
import TasksScreen from './TasksScreen';
import {
  View,
  Text,
  TextInput,
  TouchableOpacity,
  StyleSheet,
  ActivityIndicator,
  KeyboardAvoidingView,
  Platform,
  StatusBar,
} from 'react-native';

const API_URL = 'http://192.168.1.106:8083/api/v1';

export default function App() {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState('');
  const [user, setUser] = useState(null);
  const [screen, setScreen] = useState('dashboard');

  async function getCsrfToken() {
    const response = await fetch(`${API_URL}/auth/csrf`, {
      method: 'GET',
      credentials: 'include',
    });

    if (!response.ok) {
      throw new Error('Nu s-a putut obtine tokenul CSRF.');
    }

    return await response.json();
  }

  async function handleLogin() {
    if (!username.trim() || !password) {
      setError('Completeaza utilizatorul si parola.');
      return;
    }

    setLoading(true);
    setError('');

    try {
      const csrf = await getCsrfToken();

      const response = await fetch(`${API_URL}/auth/login`, {
        method: 'POST',
        credentials: 'include',
        headers: {
          'Content-Type': 'application/json',
          [csrf.headerName]: csrf.token,
        },
        body: JSON.stringify({
          username: username.trim(),
          password: password,
        }),
      });

      if (!response.ok) {
        if (response.status === 401) {
          throw new Error('Utilizator sau parola incorecta.');
        }

        throw new Error(`Autentificare esuata: HTTP ${response.status}`);
      }

      const meResponse = await fetch(`${API_URL}/auth/me`, {
        method: 'GET',
        credentials: 'include',
      });

      if (!meResponse.ok) {
        throw new Error(
            `Verificarea sesiunii a esuat: HTTP ${meResponse.status}`
        );
      }

      const authenticatedUser = await meResponse.json();

      setUser(authenticatedUser);
      setPassword('');
    } catch (err) {
      setError(err.message || 'Conexiunea cu serverul a esuat.');
    } finally {
      setLoading(false);
    }
  }

  async function handleLogout() {
    setLoading(true);
    setError('');

    try {
      const csrf = await getCsrfToken();

      const response = await fetch(`${API_URL}/auth/logout`, {
        method: 'POST',
        credentials: 'include',
        headers: {
          [csrf.headerName]: csrf.token,
        },
      });

      if (!response.ok) {
        throw new Error(`Deconectare esuata: HTTP ${response.status}`);
      }

      setUser(null);
      setUsername('');
      setPassword('');
    } catch (err) {
      setError(err.message);
    } finally {
      setLoading(false);
    }
  }

  if (user && screen === 'tasks') {
    return (
        <TasksScreen
            apiUrl={API_URL}
            user={user}
            onBack={() => setScreen('dashboard')}
        />
    );
  }

  if (user) {
    return (
        <View style={styles.dashboard}>
          <StatusBar barStyle="dark-content" />

          <Text style={styles.dashboardTitle}>Dashboard</Text>
          <Text style={styles.subtitle}>Hotel Staff & Guests</Text>

          <View style={styles.card}>
            <Text style={styles.success}>
              Autentificare reusita
            </Text>

            <Text style={styles.welcome}>
              Bine ai revenit, {user.username}!
            </Text>

            <Text style={styles.info}>
              Rol: {user.role}
            </Text>

            <Text style={styles.info}>
              ID angajat: {user.employeeId}
            </Text>

            <TouchableOpacity
                style={styles.button}
                onPress={() => setScreen('tasks')}
                disabled={loading}
            >
              <Text style={styles.buttonText}>
                Vezi sarcinile
              </Text>
            </TouchableOpacity>

            {error ? (
                <Text style={styles.error}>{error}</Text>
            ) : null}

            <TouchableOpacity
                style={[styles.button, loading && styles.disabled]}
                onPress={handleLogout}
                disabled={loading}
            >
              <Text style={styles.buttonText}>
                {loading ? 'Se proceseaza...' : 'Iesire din cont'}
              </Text>
            </TouchableOpacity>
          </View>
        </View>
    );
  }

  return (
      <KeyboardAvoidingView
          style={styles.container}
          behavior={Platform.OS === 'ios' ? 'padding' : 'height'}
      >
        <StatusBar barStyle="light-content" />

        <View style={styles.logo}>
          <Text style={styles.logoText}>H</Text>
        </View>

        <Text style={styles.title}>
          Hotel Staff & Guests
        </Text>

        <Text style={styles.loginSubtitle}>
          Aplicatie mobila pentru personalul hotelului
        </Text>

        <View style={styles.card}>
          <Text style={styles.cardTitle}>Autentificare</Text>

          <Text style={styles.label}>Utilizator</Text>

          <TextInput
              style={styles.input}
              placeholder="Introdu utilizatorul"
              placeholderTextColor="#94a3b8"
              value={username}
              onChangeText={setUsername}
              autoCapitalize="none"
              autoCorrect={false}
              editable={!loading}
          />

          <Text style={styles.label}>Parola</Text>

          <TextInput
              style={styles.input}
              placeholder="Introdu parola"
              placeholderTextColor="#94a3b8"
              value={password}
              onChangeText={setPassword}
              secureTextEntry
              autoCapitalize="none"
              autoCorrect={false}
              editable={!loading}
          />

          {error ? (
              <Text style={styles.error}>{error}</Text>
          ) : null}

          <TouchableOpacity
              style={[styles.button, loading && styles.disabled]}
              onPress={handleLogin}
              disabled={loading}
          >
            {loading ? (
                <ActivityIndicator color="#ffffff" />
            ) : (
                <Text style={styles.buttonText}>
                  Autentificare
                </Text>
            )}
          </TouchableOpacity>
        </View>

        <Text style={styles.footer}>
          Hotel Management · Mobile
        </Text>
      </KeyboardAvoidingView>
  );
}

const styles = StyleSheet.create({
  container: {
    flex: 1,
    backgroundColor: '#172337',
    justifyContent: 'center',
    paddingHorizontal: 24,
  },
  logo: {
    width: 68,
    height: 68,
    borderRadius: 18,
    backgroundColor: '#3474eb',
    alignSelf: 'center',
    alignItems: 'center',
    justifyContent: 'center',
    marginBottom: 20,
  },
  logoText: {
    color: '#ffffff',
    fontSize: 38,
    fontWeight: 'bold',
  },
  title: {
    fontSize: 27,
    fontWeight: 'bold',
    color: '#ffffff',
    textAlign: 'center',
  },
  loginSubtitle: {
    color: '#a9b8cf',
    fontSize: 14,
    textAlign: 'center',
    marginTop: 10,
    marginBottom: 30,
  },
  card: {
    backgroundColor: '#ffffff',
    padding: 24,
    borderRadius: 18,
  },
  cardTitle: {
    fontSize: 23,
    fontWeight: 'bold',
    color: '#172337',
    marginBottom: 24,
  },
  label: {
    fontSize: 14,
    color: '#334155',
    fontWeight: '600',
    marginBottom: 8,
  },
  input: {
    backgroundColor: '#f8fafc',
    borderWidth: 1,
    borderColor: '#dbe3ef',
    borderRadius: 10,
    padding: 15,
    fontSize: 16,
    color: '#172337',
    marginBottom: 20,
  },
  button: {
    backgroundColor: '#3474eb',
    padding: 16,
    borderRadius: 10,
    alignItems: 'center',
    marginTop: 10,
  },
  buttonText: {
    color: '#ffffff',
    fontWeight: 'bold',
    fontSize: 16,
  },
  disabled: {
    opacity: 0.6,
  },
  error: {
    color: '#b91c1c',
    backgroundColor: '#fee2e2',
    borderRadius: 8,
    padding: 12,
    marginBottom: 12,
  },
  footer: {
    color: '#94a3b8',
    textAlign: 'center',
    marginTop: 30,
    fontSize: 12,
  },
  dashboard: {
    flex: 1,
    backgroundColor: '#f1f5f9',
    paddingTop: 80,
    paddingHorizontal: 24,
  },
  dashboardTitle: {
    fontSize: 30,
    fontWeight: 'bold',
    color: '#172337',
  },
  subtitle: {
    color: '#64748b',
    marginTop: 6,
    marginBottom: 25,
  },
  success: {
    color: '#047857',
    backgroundColor: '#dcfce7',
    padding: 12,
    borderRadius: 8,
    marginBottom: 20,
    textAlign: 'center',
  },
  welcome: {
    fontSize: 21,
    fontWeight: 'bold',
    color: '#172337',
    marginBottom: 16,
  },
  info: {
    color: '#475569',
    fontSize: 16,
    marginBottom: 12,
  },
});

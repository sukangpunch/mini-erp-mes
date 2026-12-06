import { Navigate, createBrowserRouter } from 'react-router'
import { ErpPage } from './erp/ErpPage'
import { Layout } from './Layout'
import { MesPage } from './mes/MesPage'

export const router = createBrowserRouter([
  {
    path: '/',
    element: <Layout />,
    children: [
      { index: true, element: <Navigate to="/erp" replace /> },
      { path: 'erp', element: <ErpPage /> },
      { path: 'mes', element: <MesPage /> },
    ],
  },
])

import { SalesOrderDialog } from './SalesOrderDialog'
import { SalesOrderList } from './SalesOrderList'
import { ShipmentList } from './ShipmentList'
import { StockTable } from './StockTable'

export function ErpPage() {
  return (
    <div className="flex flex-col gap-4">
      <SalesOrderDialog />
      <SalesOrderList />
      <StockTable />
      <ShipmentList />
    </div>
  )
}
